package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * 移植自 1.20.1。改动只有两处：
 * <ul>
 *   <li>{@code Supplier<NetworkEvent.Context>} → {@link PacketContext}</li>
 *   <li>{@code IGunOperator.fromLivingEntity(...).aim(...)} → {@link GunOperatorHooks#aim}</li>
 * </ul>
 * 线格式（1 个 boolean）与原版一致，1.20.1 的客户端/服务端仍然谈得上话。
 */
public class ClientMessagePlayerAim {
    private final boolean isAim;

    public ClientMessagePlayerAim(boolean isAim) {
        this.isAim = isAim;
    }

    public static void encode(ClientMessagePlayerAim message, FriendlyByteBuf buf) {
        buf.writeBoolean(message.isAim);
    }

    public static ClientMessagePlayerAim decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerAim(buf.readBoolean());
    }

    public static void handle(ClientMessagePlayerAim message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                GunOperatorHooks.aim(entity, message.isAim);
            });
        }
        context.setPacketHandled(true);
    }
}
