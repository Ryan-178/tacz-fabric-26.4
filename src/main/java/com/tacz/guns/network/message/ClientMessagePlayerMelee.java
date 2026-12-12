package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import java.util.function.Supplier;

public class ClientMessagePlayerMelee {
    public static void encode(ClientMessagePlayerMelee message, FriendlyByteBuf buf) {
    }

    public static ClientMessagePlayerMelee decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerMelee();
    }

    public static void handle(ClientMessagePlayerMelee message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                GunOperatorHooks.melee(entity);
            });
        }
        context.setPacketHandled(true);
    }
}
