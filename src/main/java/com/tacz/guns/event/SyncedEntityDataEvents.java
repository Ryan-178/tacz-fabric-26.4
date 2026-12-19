package com.tacz.guns.event;

import com.tacz.guns.entity.sync.ModSyncedEntityData;
import com.tacz.guns.entity.sync.core.DataEntry;
import com.tacz.guns.entity.sync.core.DataHolder;
import com.tacz.guns.entity.sync.core.SyncedDataKey;
import com.tacz.guns.entity.sync.core.SyncedEntityData;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ServerMessageUpdateEntityData;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 移植自 1.20.1 的 {@code com.tacz.guns.event.SyncedEntityDataEvent}。
 *
 * <p>原版用 5 个 Forge 事件驱动同步框架，这里逐个换成 Fabric 的等价物：</p>
 *
 * <table border="1">
 *   <tr><th>1.20.1 Forge</th><th>26.4 Fabric</th><th>状态</th></tr>
 *   <tr><td>{@code AttachCapabilitiesEvent<Entity>}</td><td>不需要：{@code DataHolderStore} 直接用
 *       {@code WeakHashMap<Entity, DataHolder>} 挂数据</td><td>已替代</td></tr>
 *   <tr><td>{@code PlayerEvent.StartTracking}</td><td><b>Fabric 无对应事件</b>（需要 mixin 到
 *       {@code ChunkMap.TrackedEntity}）</td><td>缺失，见下</td></tr>
 *   <tr><td>{@code EntityJoinLevelEvent}</td><td>{@code ServerPlayConnectionEvents.JOIN}</td>
 *       <td>已替代（仅覆盖玩家自己）</td></tr>
 *   <tr><td>{@code PlayerEvent.Clone}</td><td>未接线：数据本就不落盘（{@code WeakHashMap}），
 *       重生后是新实体新 holder，语义等价于“全部重置”</td><td>降级</td></tr>
 *   <tr><td>{@code TickEvent.ServerTickEvent(END)}</td><td>{@code ServerTickEvents.END_SERVER_TICK}</td>
 *       <td>已替代</td></tr>
 * </table>
 *
 * <p><b>StartTracking 缺失的实际影响：</b>新玩家（或新进入视野的玩家）不会立刻收到某个实体的
 * 同步数据初值，要等该实体的值真正发生变化时才会补上。因为 {@code SyncMode.ALL} / {@code SELF_ONLY}
 * 的这些 key（冷却、换弹状态、瞄准进度…）都是“每 tick 在变”的，最多延迟 1 tick 就会自愈，
 * 所以暂不引入 mixin。若后续发现客户端有“首帧读到默认值”的问题，再补
 * {@code ChunkMap$TrackedEntity} 的 mixin。</p>
 */
public final class SyncedEntityDataEvents {
    private SyncedEntityDataEvents() {
    }

    /** 对应 1.20.1 {@code CommonRegistry} 里的 {@code event.enqueueWork(ModSyncedEntityData::init)} + 事件注册。 */
    public static void init() {
        ModSyncedEntityData.init();

        // 玩家进服：把自己身上的全部同步数据推一遍（对应 EntityJoinLevelEvent 的玩家分支）
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            // 先下发枪包：客户端必须先在本地有数据，后面的实体同步里才解析得出枪 id。
            com.tacz.guns.resource.network.GunPackSyncSender.sendTo(player);
            // 对应上游 event/SyncBaseTimestamp（EntityJoinLevelEvent）：玩家进世界就对齐射击基准时钟。
            // 不做的话第一枪必因时间戳超窗被拒（NETWORK_FAIL），要等失败回包才补课，手感上等于「第一枪哑火」。
            NetworkHandler.CHANNEL.sendToPlayer(player,
                    new com.tacz.guns.network.message.ServerMessageSyncBaseTimestamp());
            DataHolder holder = SyncedEntityData.instance().getDataHolder(player);
            if (holder == null) {
                return;
            }
            List<DataEntry<?, ?>> entries = holder.gatherAll();
            if (!entries.isEmpty()) {
                NetworkHandler.CHANNEL.sendToPlayer(player, new ServerMessageUpdateEntityData(player.getId(), entries));
            }
        });

        // 服务端 tick 收尾：把这一 tick 攒下的脏数据发出去
        ServerTickEvents.END_SERVER_TICK.register(server -> onServerTick());
    }

    /** 对应 1.20.1 的 {@code onServerTick}。 */
    private static void onServerTick() {
        SyncedEntityData instance = SyncedEntityData.instance();
        if (!instance.isDirty()) {
            return;
        }
        List<Entity> dirtyEntities = instance.getDirtyEntities();
        if (dirtyEntities.isEmpty()) {
            instance.setDirty(false);
            return;
        }
        for (Entity entity : dirtyEntities) {
            DataHolder holder = instance.getDataHolder(entity);
            if (holder == null || !holder.isDirty()) {
                continue;
            }
            List<DataEntry<?, ?>> entries = holder.gatherDirty();
            if (entries.isEmpty()) {
                continue;
            }
            List<DataEntry<?, ?>> selfEntries = entries.stream()
                    .filter(entry -> entry.getKey().syncMode().isSelf())
                    .collect(Collectors.toList());
            if (!selfEntries.isEmpty() && entity instanceof ServerPlayer serverPlayer) {
                NetworkHandler.CHANNEL.sendToPlayer(serverPlayer,
                        new ServerMessageUpdateEntityData(entity.getId(), selfEntries));
            }
            List<DataEntry<?, ?>> trackingEntries = entries.stream()
                    .filter(entry -> entry.getKey().syncMode().isTracking())
                    .collect(Collectors.toList());
            if (!trackingEntries.isEmpty()) {
                NetworkHandler.CHANNEL.sendToTrackingEntity(entity,
                        new ServerMessageUpdateEntityData(entity.getId(), trackingEntries));
            }
            holder.clean();
        }
        dirtyEntities.clear();
        instance.setDirty(false);
    }

    /**
     * 对应 1.20.1 的 {@code onPlayerClone}：把旧实体的数据搬到新实体。
     *
     * <p>当前没有接线（Fabric 侧缺少 {@code ServerPlayerEvents.COPY_FROM} 所必需的实体事件模块引用，
     * 且数据本身不落盘）。保留此方法是为了将来接上 mixin 或 Fabric 事件时语义一致。</p>
     */
    public static void copyDataOnClone(Entity oldEntity, Entity newEntity, boolean wasDeath) {
        DataHolder oldHolder = SyncedEntityData.instance().getDataHolder(oldEntity);
        if (oldHolder == null) {
            return;
        }
        DataHolder newHolder = SyncedEntityData.instance().getDataHolder(newEntity);
        if (newHolder == null) {
            return;
        }
        Map<SyncedDataKey<?, ?>, DataEntry<?, ?>> dataMap = new HashMap<>(oldHolder.dataMap);
        if (wasDeath) {
            dataMap.entrySet().removeIf(entry -> !entry.getKey().persistent());
        }
        newHolder.dataMap = dataMap;
    }
}
