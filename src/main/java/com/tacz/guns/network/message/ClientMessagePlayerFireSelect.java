package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** 移植自 1.20.1：空包体，表示“玩家切换开火模式”。 */
public class ClientMessagePlayerFireSelect {
    public static void encode(ClientMessagePlayerFireSelect message, FriendlyByteBuf buf) {
    }

    public static ClientMessagePlayerFireSelect decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerFireSelect();
    }

    public static void handle(ClientMessagePlayerFireSelect message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                GunOperatorHooks.fireSelect(entity);
            });
        }
        context.setPacketHandled(true);
    }
}
