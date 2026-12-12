package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import java.util.function.Supplier;

public class ClientMessagePlayerCancelReload {
    public ClientMessagePlayerCancelReload() {
    }

    public static void encode(ClientMessagePlayerCancelReload message, FriendlyByteBuf buf) {
    }

    public static ClientMessagePlayerCancelReload decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerCancelReload();
    }

    public static void handle(ClientMessagePlayerCancelReload message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                GunOperatorHooks.cancelReload(entity);
            });
        }
        context.setPacketHandled(true);
    }
}
