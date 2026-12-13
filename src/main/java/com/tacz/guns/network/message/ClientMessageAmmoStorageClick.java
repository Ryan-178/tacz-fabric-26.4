package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.inventory.AmmoStorageMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** 弹药箱里对某一类弹药的操作（不是原版槽位点击，条目是虚拟的）。 */
public record ClientMessageAmmoStorageClick(int containerId, int entryId, AmmoStorageMenu.Action action) {
    public static void encode(ClientMessageAmmoStorageClick message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeVarInt(message.entryId);
        buf.writeEnum(message.action);
    }

    public static ClientMessageAmmoStorageClick decode(FriendlyByteBuf buf) {
        return new ClientMessageAmmoStorageClick(buf.readVarInt(), buf.readVarInt(),
                buf.readEnum(AmmoStorageMenu.Action.class));
    }

    public static void handle(ClientMessageAmmoStorageClick message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player != null && player.containerMenu instanceof AmmoStorageMenu menu
                        && menu.containerId == message.containerId) {
                    menu.handleInteraction(player, message.entryId, message.action);
                }
            });
        }
        context.setPacketHandled(true);
    }
}
