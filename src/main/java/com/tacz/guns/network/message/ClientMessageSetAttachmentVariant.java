package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.util.VariantHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** 客户端请求把枪上某个配件的皮肤换成指定变体（null 表示恢复默认）。 */
public class ClientMessageSetAttachmentVariant {
    private final int gunSlotIndex;
    private final AttachmentType attachmentType;
    private final Identifier variantId;

    public ClientMessageSetAttachmentVariant(int gunSlotIndex, AttachmentType attachmentType, Identifier variantId) {
        this.gunSlotIndex = gunSlotIndex;
        this.attachmentType = attachmentType;
        this.variantId = variantId;
    }

    public static void encode(ClientMessageSetAttachmentVariant message, FriendlyByteBuf buf) {
        buf.writeInt(message.gunSlotIndex);
        buf.writeEnum(message.attachmentType);
        buf.writeBoolean(message.variantId != null);
        if (message.variantId != null) {
            buf.writeIdentifier(message.variantId);
        }
    }

    public static ClientMessageSetAttachmentVariant decode(FriendlyByteBuf buf) {
        int slot = buf.readInt();
        AttachmentType type = buf.readEnum(AttachmentType.class);
        Identifier variant = buf.readBoolean() ? buf.readIdentifier() : null;
        return new ClientMessageSetAttachmentVariant(slot, type, variant);
    }

    public static void handle(ClientMessageSetAttachmentVariant message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                ItemStack gunItem = player.getInventory().getItem(message.gunSlotIndex);
                IGun iGun = IGun.getIGunOrNull(gunItem);
                if (iGun == null || iGun.hasAttachmentLock(gunItem)) {
                    return;
                }
                ItemStack attachment = iGun.getAttachment(gunItem, message.attachmentType);
                if (attachment.isEmpty()) {
                    return;
                }
                ItemStack beforeRefit = gunItem.copy();
                if (message.variantId == null) {
                    VariantHelper.removeVariant(attachment);
                } else {
                    VariantHelper.setVariant(attachment, message.variantId);
                }
                iGun.installAttachment(gunItem, attachment);
                com.tacz.guns.advancement.GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
