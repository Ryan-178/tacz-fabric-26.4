package com.tacz.guns.client.network;

import com.tacz.guns.GunMod;
import com.tacz.guns.entity.sync.core.DataEntry;
import com.tacz.guns.entity.sync.core.SyncedEntityData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * {@code ServerMessageUpdateEntityData} 的客户端落点。
 *
 * <p>拆到 client 包是必须的：{@code Minecraft#level} 的静态类型是 {@code ClientLevel}，
 * 一旦写进 common 侧的消息类，常量池里就会出现 {@code net.minecraft.client.multiplayer.ClientLevel}，
 * Fabric 在专用服务端加载该类时会直接抛
 * “Cannot load class net.minecraft.client.multiplayer.ClientLevel in environment type SERVER”。</p>
 */
public final class ClientEntityDataHandler {
    private ClientEntityDataHandler() {
    }

    public static void onUpdateEntityData(int entityId, List<DataEntry<?, ?>> entries) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        if (entity == null) {
            GunMod.LOGGER.debug("[TACZ] 同步实体数据时找不到实体 id={}", entityId);
            return;
        }
        SyncedEntityData instance = SyncedEntityData.instance();
        entries.forEach(entry -> instance.set(entity, entry.getKey(), entry.getValue()));
    }
}
