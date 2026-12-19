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
        return get(modelId, null, null);
    }

    /**
     * 按 display 取的完整版：带入 display 的 {@code animation} 与 {@code use_default_animation}，
     * 让缺省动画（近战等）从内置 rifle/pistol 默认模板补齐。
     */
    @Nullable
    public static AnimatedBedrockModel get(Identifier modelId, @Nullable Identifier animationId,
                                           @Nullable String defaultAnimationType) {
        if (modelId == null) {
            return null;
        }
        AnimatedBedrockModel cached = CACHE.get(modelId);
        if (cached != null) {
            return cached;
        }
        AnimatedBedrockModel created = AnimatedBedrockModel.of(modelId, animationId, defaultAnimationType);
        if (created == null) {
            return null;
        }
        hideNonRenderBones(created);
        AnimatedBedrockModel existing = CACHE.putIfAbsent(modelId, created);
        return existing == null ? created : existing;
    }

    /**
     * 关掉不该由「画枪」负责的骨骼。
     *
     * <p>上游 {@code DisplayGunModelInstance.isHiddenGunBone} 同一套名单：手、枪口火焰、抛壳点、
     * 额外弹匣这些都是功能挂点，模型里带的立方体只是占位（或者干脆是手），
     * 跟着枪一起画就会变成两块红色方块贴在护木上。</p>
     */
    private static void hideNonRenderBones(AnimatedBedrockModel model) {
        com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel bedrock = model.getModel();
        if (bedrock == null) {
            return;
        }
        for (var entry : bedrock.getBoneMap().entrySet()) {
            String name = entry.getKey();
            if (name == null) {
                continue;
            }
            if (name.equals("lefthand_pos") || name.equals("righthand_pos")
                    || name.equals("muzzle_flash") || name.equals("mag_additional")
                    || name.equals("shell") || name.matches("shell_\\d+")) {
                entry.getValue().visible = false;
            }
            // 上游 DisplayGunModelInstance 的同一套过滤：
            // 1) laser_beam 骨骼只是挂点，真正光束由 BeamRenderer 按变换单独画，模型里自带的方块不能画出来；
            // 2) 配件（瞄具/机瞄）里所有以 division 开头的骨骼是「分划板」，原版只在开镜时用模板缓冲限制在
            //    目镜投影内绘制，平时整条隐藏。它们动辄 100×100 像素（6 格多宽）的黑色方块，不隐藏就会在
            //    视野/人物身前出现巨大的黑色齿轮状剪影（实测 ACOG 的 division 4 片旋转方块 = 大黑星）。
            if (name.startsWith("laser_beam") || name.startsWith("division")) {
                entry.getValue().visible = false;
            }
            // 发光件（分划、红点等命名以 _illuminated 结尾的骨骼）按上游规则给全亮光照。
            if (name.endsWith("_illuminated")) {
                entry.getValue().illuminated = true;
            }
        }
    }

    /** 调用方已经知道动画 id 时，直接登记，避免缓存里的是用猜的动画 id 建出来的实例。 */
    public static void put(Identifier modelId, AnimatedBedrockModel model) {
        if (modelId != null && model != null) {
            hideNonRenderBones(model);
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
