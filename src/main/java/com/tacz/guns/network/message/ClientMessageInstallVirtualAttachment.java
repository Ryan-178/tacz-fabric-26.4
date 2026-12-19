package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.util.VirtualOemAttachment;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** 客户端请求装一个「虚拟 OEM 配件」（枪自带、不进背包的那种）。 */
public class ClientMessageInstallVirtualAttachment {
    private final int gunSlotIndex;
    private final AttachmentType attachmentType;
    private final Identifier attachmentId;

    public ClientMessageInstallVirtualAttachment(int gunSlotIndex, AttachmentType attachmentType, Identifier attachmentId) {
        this.gunSlotIndex = gunSlotIndex;
        this.attachmentType = attachmentType;
        this.attachmentId = attachmentId;
    }

    public static void encode(ClientMessageInstallVirtualAttachment message, FriendlyByteBuf buf) {
        buf.writeInt(message.gunSlotIndex);
        buf.writeEnum(message.attachmentType);
        buf.writeIdentifier(message.attachmentId);
    }

    public static ClientMessageInstallVirtualAttachment decode(FriendlyByteBuf buf) {
        return new ClientMessageInstallVirtualAttachment(buf.readInt(), buf.readEnum(AttachmentType.class),
                buf.readIdentifier());
    }

    public static void handle(ClientMessageInstallVirtualAttachment message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                Inventory inventory = player.getInventory();
                ItemStack gunItem = inventory.getItem(message.gunSlotIndex);
                IGun iGun = IGun.getIGunOrNull(gunItem);
                if (iGun == null || iGun.hasAttachmentLock(gunItem)) {
                    return;
                }
                if (!VirtualOemAttachment.isAllowedVirtualOem(iGun.getGunId(gunItem),
                        message.attachmentId, message.attachmentType)) {
                    return;
                }
                ItemStack virtualAttachment = AttachmentItemBuilder.create().setId(message.attachmentId).build();
                IAttachment iAttachment = IAttachment.getIAttachmentOrNull(virtualAttachment);
                if (iAttachment == null
                        || iAttachment.getType(virtualAttachment) != message.attachmentType
                        || !iGun.allowAttachment(gunItem, virtualAttachment)) {
                    return;
                }
                ItemStack oldAttachment = iGun.getAttachment(gunItem, message.attachmentType).copy();
                if (!oldAttachment.isEmpty() && !VirtualOemAttachment.isMarked(oldAttachment)
                        && inventory.getFreeSlot() == -1) {
                    return;
                }
                ItemStack beforeRefit = gunItem.copy();
                VirtualOemAttachment.mark(virtualAttachment);
                iGun.installAttachment(gunItem, virtualAttachment);
                if (!oldAttachment.isEmpty() && !VirtualOemAttachment.isMarked(oldAttachment)) {
                    inventory.add(oldAttachment);
                }
                com.tacz.guns.advancement.GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
