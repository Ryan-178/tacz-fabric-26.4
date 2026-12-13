package com.tacz.guns.network.message;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 枪包同步：服务端把自己的枪包数据发给客户端。
 *
 * <p>1.20.1 里这是一整套子系统（{@code GunPackSync} 压缩分片 + 客户端接收器 + 资源覆盖），
 * 因为当时玩家可以把枪包丢进 {@code config/tacz/} 目录，人人都可能不一样。</p>
 *
 * <p>本移植版把默认枪包直接打进 jar 的 {@code resourcepacks/tacz_default_gun/}，
 * 服务端和客户端跑的是同一个 jar，数据天然一致，所以这条消息在 26.4 端口降级为
 * <b>协议握手</b>：只带一个格式版本号，客户端收到后确认版本并在日志里记一笔，
 * 不再走压缩传输。这样既保持 17 条消息的协议完整，也避免了为「下载自己已经有的东西」
 * 再实现一套压缩分片代码。</p>
 */
public class ServerMessageSyncGunPack {
    /** 枪包数据格式版本；服务端和客户端不一致时只记录警告，不阻断连接。 */
    public static final int FORMAT_VERSION = 1;

    private final int formatVersion;

    public ServerMessageSyncGunPack() {
        this(FORMAT_VERSION);
    }

    public ServerMessageSyncGunPack(int formatVersion) {
        this.formatVersion = formatVersion;
    }

    public static void encode(ServerMessageSyncGunPack message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.formatVersion);
    }

    public static ServerMessageSyncGunPack decode(FriendlyByteBuf buf) {
        return new ServerMessageSyncGunPack(buf.readVarInt());
    }

    public static void handle(ServerMessageSyncGunPack message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                if (message.formatVersion != FORMAT_VERSION) {
                    GunMod.LOGGER.warn("服务端枪包格式版本 {} 与本地 {} 不一致，可能出现模型或数据缺失",
                            message.formatVersion, FORMAT_VERSION);
                } else {
                    GunMod.LOGGER.info("枪包同步握手完成（格式版本 {}）", message.formatVersion);
                }
            });
        }
        context.setPacketHandled(true);
    }

    public int getFormatVersion() {
        return formatVersion;
    }
}
