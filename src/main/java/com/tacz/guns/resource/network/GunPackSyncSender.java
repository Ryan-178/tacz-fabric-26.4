package com.tacz.guns.resource.network;

import com.tacz.guns.GunMod;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ServerMessageSyncGunPack;
import com.tacz.guns.resource.CommonAssetsManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

/**
 * 服务端侧：把当前加载好的枪包数据打包成压缩分片，玩家进服时下发。
 *
 * <p>分片只压一次、所有人复用，所以缓存起来；资源重载（{@code /reload}）后失效重算。</p>
 */
public final class GunPackSyncSender {
    private static volatile List<ServerMessageSyncGunPack> cachedParts;

    private GunPackSyncSender() {
    }

    /** 资源重载后清缓存，下次有人进服重新打包。 */
    public static void invalidate() {
        cachedParts = null;
    }

    /** 给一个玩家发送完整枪包。数据为空时什么都不发。 */
    public static void sendTo(ServerPlayer player) {
        List<ServerMessageSyncGunPack> parts = parts();
        if (parts.isEmpty()) {
            return;
        }
        for (ServerMessageSyncGunPack part : parts) {
            NetworkHandler.sendToClientPlayer(part, player);
        }
        GunMod.LOGGER.info("已向 {} 下发枪包（{} 片）", player.getGameProfile().name(), parts.size());
    }

    private static List<ServerMessageSyncGunPack> parts() {
        List<ServerMessageSyncGunPack> current = cachedParts;
        if (current != null) {
            return current;
        }
        synchronized (GunPackSyncSender.class) {
            if (cachedParts != null) {
                return cachedParts;
            }
            Map<DataType, Map<Identifier, String>> cache = CommonAssetsManager.getInstance().getNetworkCache();
            List<ServerMessageSyncGunPack> built;
            try {
                built = ServerMessageSyncGunPack.createMessages(cache);
            } catch (RuntimeException e) {
                GunMod.LOGGER.warn("打包枪包数据失败，本次不下发", e);
                built = List.of();
            }
            cachedParts = built;
            return built;
        }
    }
}
