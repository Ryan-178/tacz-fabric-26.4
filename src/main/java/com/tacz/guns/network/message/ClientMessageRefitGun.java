package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** 客户端请求把背包里某个配件装到枪上。服务端重新校验类型与是否允许。 */
public class ClientMessageRefitGun {
    private final int attachmentSlotIndex;
    private final int gunSlotIndex;
    private final AttachmentType attachmentType;

    public ClientMessageRefitGun(int attachmentSlotIndex, int gunSlotIndex, AttachmentType attachmentType) {
        this.attachmentSlotIndex = attachmentSlotIndex;
        this.gunSlotIndex = gunSlotIndex;
        this.attachmentType = attachmentType;
    }

    public static void encode(ClientMessageRefitGun message, FriendlyByteBuf buf) {
        buf.writeInt(message.attachmentSlotIndex);
        buf.writeInt(message.gunSlotIndex);
        buf.writeEnum(message.attachmentType);
    }

    public static ClientMessageRefitGun decode(FriendlyByteBuf buf) {
        return new ClientMessageRefitGun(buf.readInt(), buf.readInt(), buf.readEnum(AttachmentType.class));
    }

    public static void handle(ClientMessageRefitGun message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                Inventory inventory = player.getInventory();
                ItemStack attachmentItem = inventory.getItem(message.attachmentSlotIndex);
                ItemStack gunItem = inventory.getItem(message.gunSlotIndex);
                IGun iGun = IGun.getIGunOrNull(gunItem);
                if (iGun == null || attachmentItem.isEmpty()) {
                    return;
                }
                if (iGun.hasAttachmentLock(gunItem)) {
                    return;
                }
                if (!iGun.allowAttachment(gunItem, attachmentItem)) {
                    return;
                }
                IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachmentItem);
                if (iAttachment == null) {
                    return;
                }
                // 以配件物品自身的类型为准，不信任客户端传来的类型。
                AttachmentType realType = iAttachment.getType(attachmentItem);
                ItemStack oldAttachment = iGun.getAttachment(gunItem, realType).copy();
                ItemStack beforeRefit = gunItem.copy();
                iGun.installAttachment(gunItem, attachmentItem.copyWithCount(1));
                attachmentItem.shrink(1);
                if (attachmentItem.isEmpty()) {
                    inventory.setItem(message.attachmentSlotIndex, ItemStack.EMPTY);
                }
                if (!oldAttachment.isEmpty()) {
                    if (!inventory.add(oldAttachment)) {
                        player.drop(oldAttachment, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                }
                com.tacz.guns.advancement.GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
