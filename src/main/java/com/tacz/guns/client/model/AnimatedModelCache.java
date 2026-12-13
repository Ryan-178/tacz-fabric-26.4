package com.tacz.guns.client.model;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动画模型的共享表。
 *
 * <p>同一把枪在同一时刻只有一份姿态，所以不能每个物品渲染各建一个实例——那样每帧都会
 * 互相覆盖骨骼字段，看起来像在抖。这里按模型 id 缓存，渲染器与 tick 推进共用同一个对象。</p>
 */
public final class AnimatedModelCache {
    private static final Map<Identifier, AnimatedBedrockModel> CACHE = new ConcurrentHashMap<>();

    private AnimatedModelCache() {
    }

    @Nullable
    public static AnimatedBedrockModel get(Identifier modelId) {
        if (modelId == null) {
            return null;
        }
        AnimatedBedrockModel cached = CACHE.get(modelId);
        if (cached != null) {
            return cached;
        }
        AnimatedBedrockModel created = AnimatedBedrockModel.of(modelId);
        if (created == null) {
            return null;
        }
        AnimatedBedrockModel existing = CACHE.putIfAbsent(modelId, created);
        return existing == null ? created : existing;
    }

    /** 调用方已经知道动画 id 时，直接登记，避免缓存里的是用猜的动画 id 建出来的实例。 */
    public static void put(Identifier modelId, AnimatedBedrockModel model) {
        if (modelId != null && model != null) {
            CACHE.put(modelId, model);
        }
    }

    /** 每帧推进所有缓存的模型。 */
    public static void tickAll() {
        for (AnimatedBedrockModel model : CACHE.values()) {
            model.tick();
        }
    }

    /** 资源重载后清空，避免继续用旧的模型实例。 */
    public static void clear() {
        CACHE.clear();
    }
}
