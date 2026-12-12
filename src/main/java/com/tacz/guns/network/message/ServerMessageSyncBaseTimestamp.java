package com.tacz.guns.network.message;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.ClockSync;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 移植自 1.20.1：服务端 → 客户端同步基准时间戳，客户端立刻回执。
 *
 * <p>用途是让双方的动画/冷却计时共用一个原点。1.20.1 把时间戳写进 {@code LocalPlayerDataHolder}，
 * 这里先落到 {@link ClockSync}（见该类注释）。</p>
 */
public class ServerMessageSyncBaseTimestamp {

    public ServerMessageSyncBaseTimestamp() {
    }

    public static void encode(ServerMessageSyncBaseTimestamp message, FriendlyByteBuf buf) {
    }

    public static ServerMessageSyncBaseTimestamp decode(FriendlyByteBuf buf) {
        return new ServerMessageSyncBaseTimestamp();
    }

    public static void handle(ServerMessageSyncBaseTimestamp message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            long timestamp = GunTime.nowMillis();
            context.enqueueWork(() -> updateBaseTimestamp(timestamp));
        }
        context.setPacketHandled(true);
        // 对应 Forge 的 CHANNEL.reply(...)
        NetworkHandler.CHANNEL.reply(new ClientMessageSyncBaseTimestamp(), context);
    }

    private static void updateBaseTimestamp(long timestamp) {
        ClockSync.setClientBaseTimestamp(timestamp);
        GunMod.LOGGER.debug("[TACZ] 更新客户端基准时间戳: {}", ClockSync.getClientBaseTimestamp());
    }
}
