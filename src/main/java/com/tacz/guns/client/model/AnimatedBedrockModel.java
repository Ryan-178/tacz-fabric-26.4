package com.tacz.guns.client.model;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockAnimationResourceSet;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.maydaymemory.mae.basic.Pose;
import com.maydaymemory.mae.control.runner.AnimationContext;
import com.maydaymemory.mae.control.runner.AnimationRunner;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 带骨骼动画的 bedrock 模型。
 *
 * <p>把三件事连起来：{@link BedrockModelResourceSet} 里的静态模型、
 * {@link BedrockAnimationResourceSet} 里的动画数据、mae 的关键帧求值器。
 * 每帧推进一次时间轴，把算出的 {@link Pose} 写回骨骼，再交给渲染——骨骼字段是
 * {@code public} 且可写的，所以这里不需要重建模型。</p>
 *
 * <p>时间轴单位是纳秒，这是 mae 的约定（{@code Progress} 直接转秒去采样）。</p>
 */
public final class AnimatedBedrockModel {
    private final BedrockModel model;
    private final Map<String, BedrockAnimation> animations;

    @Nullable
    private AnimationRunner runner;
    @Nullable
    private AnimationContext context;
    private long animationNanos;
    private long lastTickNanos;
    /** 上一次采样音效时间轴的位置（秒），按 (prev, now] 区间取，保证每个关键帧只播一次。 */
    private float lastSoundSampleS;
    /** 音效实例挂靠的实体；为 null 时不播音效（例如 GUI 里的预览模型）。 */
    @Nullable
    private net.minecraft.world.entity.Entity soundOwner;
    private boolean looping;
    @Nullable
    private String currentAnimation;

    private AnimatedBedrockModel(BedrockModel model, Map<String, BedrockAnimation> animations) {
        this.model = model;
        this.animations = animations;
    }

    /** 按模型 id 构建；模型不存在时返回 null。动画 id 由模型 id 推导，推导不到再退回同名。 */
    @Nullable
    public static AnimatedBedrockModel of(Identifier modelId) {
        return of(modelId, guessAnimationId(modelId));
    }

    /**
     * @param animationId 枪包 display json 里的 {@code "animation"} 字段（{@code tacz:ak47}）。
     *                    注意它与模型 id（{@code tacz:gun/ak47_geo}）不是同一个东西，不能互相顶替。
     */
    @Nullable
    public static AnimatedBedrockModel of(Identifier modelId, @Nullable Identifier animationId) {
        return of(modelId, animationId, null);
    }

    /**
     * @param defaultAnimationType display json 的 {@code use_default_animation}（{@code rifle}/{@code pistol}）。
     *                             枪包自带动画里缺失的（例如近战 {@code melee_stock}/{@code melee_push}、
     *                             {@code melee_bayonet_1..3}）从内置默认动画补齐，同名时枪包自带的优先——
     *                             对齐上游 {@code GunDisplayInstance.checkAnimation} 的
     *                             {@code providePrototypeIfAbsent}。
     */
    @Nullable
    public static AnimatedBedrockModel of(Identifier modelId, @Nullable Identifier animationId,
                                          @Nullable String defaultAnimationType) {
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(modelId);
        if (model == null) {
            return null;
        }
        Map<String, BedrockAnimation> byName = new HashMap<>();
        // 关键：必须把 model 作为骨骼索引提供者传进去，动画的位移/旋转通道才会绑定到骨骼；
        // 传 null 会被 BedrockAnimation.createAnimation 整段跳过（只剩声音）。
        BedrockAnimationResourceSet animationSet = BedrockAnimationResourceSet.getInstance();
        List<BedrockAnimation> list = animationId == null ? null
                : animationSet.getAnimations(animationId, model);
        if (list == null) {
            list = animationSet.getAnimations(modelId, model);
        }
        if (list != null) {
            for (BedrockAnimation animation : list) {
                byName.put(animation.getName(), animation);
            }
        }
        Identifier defaultId = defaultAnimationId(defaultAnimationType);
        if (defaultId != null) {
            List<BedrockAnimation> defaults = animationSet.getAnimations(defaultId, model);
            if (defaults != null) {
                for (BedrockAnimation animation : defaults) {
                    byName.putIfAbsent(animation.getName(), animation);
                }
            }
        }
        return new AnimatedBedrockModel(model, Collections.unmodifiableMap(byName));
    }

    @Nullable
    private static Identifier defaultAnimationId(@Nullable String type) {
        if (type == null || type.isEmpty()) {
            return null;
        }
        return switch (type) {
            case "rifle" -> Identifier.fromNamespaceAndPath("tacz", "rifle_default");
            case "pistol" -> Identifier.fromNamespaceAndPath("tacz", "pistol_default");
            default -> null;
        };
    }

    /** {@code tacz:gun/ak47_geo} → {@code tacz:ak47}：去掉目录与 {@code _geo} 后缀。 */
    private static Identifier guessAnimationId(Identifier modelId) {
        String path = modelId.getPath();
        int slash = path.lastIndexOf('/');
        if (slash >= 0) {
            path = path.substring(slash + 1);
        }
        if (path.endsWith("_geo")) {
            path = path.substring(0, path.length() - 4);
        }
        return Identifier.fromNamespaceAndPath(modelId.getNamespace(), path);
    }

    public BedrockModel getModel() {
        return model;
    }

    public Map<String, BedrockAnimation> getAnimations() {
        return animations;
    }

    @Nullable
    public String getCurrentAnimation() {
        return currentAnimation;
    }

    /**
     * 强制从第一帧重新播放。
     *
     * <p>连发时每颗子弹都要重新拉一次后坐动画，{@link #play} 的「同名不重启」
     * 会导致第二发之后画面完全不动。</p>
     */
    public void restart(String animationName, boolean loop) {
        this.currentAnimation = null;
        this.runner = null;
        this.animationNanos = 0L;
        this.lastSoundSampleS = 0.0F;
        play(animationName, loop);
    }

    /** 指定音效的播放者（手持这把枪的玩家）。GUI 预览模型不需要设置。 */
    public void setSoundOwner(@Nullable net.minecraft.world.entity.Entity soundOwner) {
        this.soundOwner = soundOwner;
    }

    /** 播放一条动画；同名动画正在播时不重启（避免每 tick 都被触发导致卡在第一帧）。 */
    public void play(String animationName, boolean loop) {
        if (animationName == null || animationName.equals(currentAnimation) && runner != null) {
            return;
        }
        BedrockAnimation animation = animations.get(animationName);
        if (animation == null) {
            return;
        }
        float lengthS = animation.getSpecifiedEndTimeS();
        if (lengthS <= 0.0F) {
            // 静态姿势（没有 animation_length，只有一组骨骼变换）：必须立刻求值并套到骨骼上。
            // 之前这里只记了名字没有套姿势，结果 static_idle 永远不生效，枪一直停在模型原点。
            AnimationContext staticContext = new AnimationContext(0L);
            AnimationRunner staticRunner = new AnimationRunner(animation, staticContext);
            staticContext.setProgress(0L);
            applyPoseClean(staticRunner.evaluate());
            this.context = staticContext;
            this.runner = staticRunner;
            this.animationNanos = 0L;
            this.lastSoundSampleS = 0.0F;
            this.lastTickNanos = System.nanoTime();
            this.looping = true;
            this.currentAnimation = animationName;
            return;
        }
        this.context = new AnimationContext((long) (lengthS * 1_000_000_000L));
        this.runner = new AnimationRunner(animation, context);
        this.animationNanos = 0L;
        this.lastSoundSampleS = 0.0F;
        this.lastTickNanos = System.nanoTime();
        this.looping = loop;
        this.currentAnimation = animationName;
    }

    /** 采样 (fromS, toS] 区间内的音效关键帧并播放。 */
    private void playAnimationSounds(float fromS, float toS) {
        // 采样位置必须无条件推进：如果因为暂时没有音效宿主就提前 return，
        // 等宿主设置好之后 from 还停在 0，会把整条动画的音效一次性全放出来。
        lastSoundSampleS = toS;
        if (soundOwner == null || currentAnimation == null || runner == null) {
            return;
        }
        BedrockAnimation animation = animations.get(currentAnimation);
        if (animation == null) {
            return;
        }
        float from = fromS;
        if (toS <= from) {
            return;
        }
        try {
            Iterable<? extends com.maydaymemory.mae.basic.Keyframe<?>> clip =
                    animation.clip(BedrockAnimation.SOUND_CHANNEL_NAME, from, toS);
            for (com.maydaymemory.mae.basic.Keyframe<?> keyframe : clip) {
                if (keyframe.getTimeS() <= from) {
                    // clip 是闭区间，跨过一个关键帧后下一帧还会再拿到它，用 >from 过滤。
                    continue;
                }
                Object value = keyframe.getValue();
                Identifier soundId = value instanceof Identifier id ? id : null;
                if (soundId == null) {
                    continue;
                }
                com.tacz.guns.client.sound.SoundPlayManager.playSound(soundOwner, soundId, 1.0F, 1.0F);
            }
        } catch (RuntimeException ignored) {
            // 音效失败绝不能影响渲染帧。
        }
    }

    /** 停掉动画并把骨骼恢复成绑定姿势。 */
    public void stop() {
        runner = null;
        context = null;
        currentAnimation = null;
        animationNanos = 0L;
        lastSoundSampleS = 0.0F;
        model.applyPose(model.getBindPose());
    }

    /** 每帧推进；没有动画在播时什么也不做。 */
    public void tick() {
        if (runner == null || context == null) {
            return;
        }
        long now = System.nanoTime();
        long delta = Math.max(0L, now - lastTickNanos);
        lastTickNanos = now;
        float previousS = animationNanos / 1_000_000_000.0F;
        animationNanos += delta;
        float currentS = animationNanos / 1_000_000_000.0F;
        long max = context.getMaxProgress();
        if (max > 0L) {
            if (looping) {
                animationNanos %= max;
            } else if (animationNanos >= max) {
                // 非循环动画播完：复位到绑定姿势，避免停在最后一帧（结束后由动画桥切回 static_idle）。
                animationNanos = max;
                currentAnimation = null;
                runner = null;
                model.applyPose(model.getBindPose());
                return;
            }
        }
        // 换弹、拉栓、检视的每一声都在动画的 sound_effects 通道里，
        // 单发文件（ak47_reload_empty.ogg）根本不存在。不采样这条通道，
        // 动作会做、声音全无——「像枪」的感觉就是从这里丢的。
        playAnimationSounds(previousS, currentS);

        context.setProgress(animationNanos);
        Pose pose = runner.evaluate();
        applyPoseClean(pose);
    }

    /**
     * 先把所有骨骼恢复成绑定姿势，再套用本动画的 Pose。
     *
     * <p>mae 的 {@code BasicAnimation.evaluate} 只会给出<b>本动画里有关键帧的骨骼</b>，
     * {@code BedrockModel.applyPose} 也只覆盖这些骨骼；不先复位绑定姿势的话，
     * 上一条动画（例如 reload 的 root/弹匣）的最后一帧会永远留在骨骼上，
     * 切回 static_idle 后枪还歪着。</p>
     */
    private void applyPoseClean(Pose pose) {
        model.applyPose(model.getBindPose());
        model.applyPose(pose);
    }
}
