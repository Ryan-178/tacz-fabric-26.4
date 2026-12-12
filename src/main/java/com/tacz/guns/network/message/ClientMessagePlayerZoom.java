package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** 移植自 1.20.1：空包体，只表示“玩家请求开镜”。 */
public class ClientMessagePlayerZoom {
    public static void encode(ClientMessagePlayerZoom message, FriendlyByteBuf buf) {
    }

    public static ClientMessagePlayerZoom decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerZoom();
    }

    public static void handle(ClientMessagePlayerZoom message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                GunOperatorHooks.zoom(entity);
            });
        }
        context.setPacketHandled(true);
    }
}
