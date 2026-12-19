package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.util.SlotAdapterHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** 客户端请求给某个槽位挂一个转接器（让本来不兼容的配件能装进去）。 */
public class ClientMessageSetSlotAdapter {
    private final int gunSlotIndex;
    private final AttachmentType attachmentType;
    private final Identifier adapterId;

    public ClientMessageSetSlotAdapter(int gunSlotIndex, AttachmentType attachmentType, Identifier adapterId) {
        this.gunSlotIndex = gunSlotIndex;
        this.attachmentType = attachmentType;
        this.adapterId = adapterId;
    }

    public static void encode(ClientMessageSetSlotAdapter message, FriendlyByteBuf buf) {
        buf.writeInt(message.gunSlotIndex);
        buf.writeEnum(message.attachmentType);
        buf.writeBoolean(message.adapterId != null);
        if (message.adapterId != null) {
            buf.writeIdentifier(message.adapterId);
        }
    }

    public static ClientMessageSetSlotAdapter decode(FriendlyByteBuf buf) {
        int slot = buf.readInt();
        AttachmentType type = buf.readEnum(AttachmentType.class);
        Identifier adapter = buf.readBoolean() ? buf.readIdentifier() : null;
        return new ClientMessageSetSlotAdapter(slot, type, adapter);
    }

    public static void handle(ClientMessageSetSlotAdapter message, PacketContext context) {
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
                if (message.adapterId != null
                        && !SlotAdapterHelper.isSlotAdapterAvailable(gunItem, message.attachmentType, message.adapterId)) {
                    return;
                }
                ItemStack beforeRefit = gunItem.copy();
                if (message.adapterId == null) {
                    SlotAdapterHelper.removeSlotAdapter(gunItem, message.attachmentType);
                } else {
                    SlotAdapterHelper.setSlotAdapter(gunItem, message.attachmentType, message.adapterId);
                }
                com.tacz.guns.advancement.GunRefitTrigger.INSTANCE.trigger(player, beforeRefit, gunItem);
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
