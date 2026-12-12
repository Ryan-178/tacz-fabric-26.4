package com.tacz.guns.network.message;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.ClockSync;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * 移植自 1.20.1：客户端对基准时间戳同步的回执，服务端记录自己收到回执的时刻。
 */
public class ClientMessageSyncBaseTimestamp {

    public ClientMessageSyncBaseTimestamp() {
    }

    public static void encode(ClientMessageSyncBaseTimestamp message, FriendlyByteBuf buf) {
    }

    public static ClientMessageSyncBaseTimestamp decode(FriendlyByteBuf buf) {
        return new ClientMessageSyncBaseTimestamp();
    }

    public static void handle(ClientMessageSyncBaseTimestamp message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            long timestamp = GunTime.nowMillis();
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                ClockSync.setServerBaseTimestamp(timestamp);
                GunMod.LOGGER.debug("[TACZ] 更新服务端基准时间戳: {}", ClockSync.getServerBaseTimestamp());
            });
        }
        context.setPacketHandled(true);
    }
}
