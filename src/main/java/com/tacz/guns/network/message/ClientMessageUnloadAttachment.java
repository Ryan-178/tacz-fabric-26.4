package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** 客户端请求从枪上卸下某个类型的配件。 */
public class ClientMessageUnloadAttachment {
    private final AttachmentType attachmentType;

    public ClientMessageUnloadAttachment(AttachmentType attachmentType) {
        this.attachmentType = attachmentType;
    }

    public static void encode(ClientMessageUnloadAttachment message, FriendlyByteBuf buf) {
        buf.writeEnum(message.attachmentType);
    }

    public static ClientMessageUnloadAttachment decode(FriendlyByteBuf buf) {
        return new ClientMessageUnloadAttachment(buf.readEnum(AttachmentType.class));
    }

    public static void handle(ClientMessageUnloadAttachment message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                // 改装针对的是主手那把枪。
                ItemStack gunItem = player.getMainHandItem();
                IGun iGun = IGun.getIGunOrNull(gunItem);
                if (iGun == null || iGun.hasAttachmentLock(gunItem)) {
                    return;
                }
                ItemStack removed = iGun.getAttachment(gunItem, message.attachmentType).copy();
                if (removed.isEmpty()) {
                    return;
                }
                ItemStack beforeRefit = gunItem.copy();
                iGun.unloadAttachment(gunItem, message.attachmentType);
                if (!player.getInventory().add(removed)) {
                    player.drop(removed, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
                com.tacz.guns.advancement.GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
