package com.tacz.guns.entity.sync.core;

import net.minecraft.world.entity.Entity;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import com.tacz.guns.fabric.port.LazyOptional;

/**
 * 替代 Forge 的 {@code DataHolderCapabilityProvider}（Capability + LazyOptional + ICapabilitySerializable）。
 *
 * <p>Fabric 没有 Capability 系统，可选方案是 {@code AttachmentRegistry}（fabric-data-attachment-api-v1）
 * 或者自己挂一个每实体的弱引用表。这里先用后者：</p>
 *
 * <ul>
 *   <li>实现简单、不依赖额外 API；</li>
 *   <li>以实体对象为弱键，实体被回收后数据自然消失；</li>
 *   <li><b>代价：数据不落盘</b>。1.20.1 里 Forge 会在实体存盘时序列化这个 Capability
 *       （{@code serializeNBT}/{@code deserializeNBT}），现在冷却/瞄准进度这类瞬时状态重启后归零。
 *       这些数据本来就是瞬时状态，影响可接受；等 M4 需要持久化时，可换成
 *       {@code AttachmentRegistry.createPersistent(...)} 或对 {@code Entity} 加 mixin 写读 NBT。</li>
 * </ul>
 */
public final class DataHolderStore {
    private static final Map<Entity, DataHolder> HOLDERS = Collections.synchronizedMap(new WeakHashMap<>());

    public static DataHolder get(Entity entity) {
        return HOLDERS.computeIfAbsent(entity, key -> new DataHolder());
    }

    public static void remove(Entity entity) {
        HOLDERS.remove(entity);
    }

    public static int size() {
        return HOLDERS.size();
    }

    private DataHolderStore() {
    }
}
