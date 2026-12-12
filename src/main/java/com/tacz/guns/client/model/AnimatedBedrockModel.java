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
    private boolean looping;
    @Nullable
    private String currentAnimation;

    private AnimatedBedrockModel(BedrockModel model, Map<String, BedrockAnimation> animations) {
        this.model = model;
        this.animations = animations;
    }

    /** 按模型 id 构建；模型不存在时返回 null。 */
    @Nullable
    public static AnimatedBedrockModel of(Identifier modelId) {
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(modelId);
        if (model == null) {
            return null;
        }
        Map<String, BedrockAnimation> byName = new HashMap<>();
        // 动画文件名与模型 id 同名（tacz:ak47 -> animations/ak47.animation.json），
        // 这是枪包的既有约定，不为它另造索引。
        List<BedrockAnimation> list = BedrockAnimationResourceSet.getInstance().getAnimations(modelId);
        if (list != null) {
            for (BedrockAnimation animation : list) {
                byName.put(animation.getName(), animation);
            }
        }
        return new AnimatedBedrockModel(model, Collections.unmodifiableMap(byName));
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
            // 静态姿势：直接把姿势套上去，不进时间轴。
            currentAnimation = animationName;
            runner = null;
            context = null;
            return;
        }
        this.context = new AnimationContext((long) (lengthS * 1_000_000_000L));
        this.runner = new AnimationRunner(animation, context);
        this.animationNanos = 0L;
        this.lastTickNanos = System.nanoTime();
        this.looping = loop;
        this.currentAnimation = animationName;
    }

    /** 停掉动画并把骨骼恢复成绑定姿势。 */
    public void stop() {
        runner = null;
        context = null;
        currentAnimation = null;
        animationNanos = 0L;
    }

    /** 每帧推进；没有动画在播时什么也不做。 */
    public void tick() {
        if (runner == null || context == null) {
            return;
        }
        long now = System.nanoTime();
        long delta = Math.max(0L, now - lastTickNanos);
        lastTickNanos = now;
        animationNanos += delta;
        long max = context.getMaxProgress();
        if (max > 0L) {
            if (looping) {
                animationNanos %= max;
            } else if (animationNanos >= max) {
                animationNanos = max;
                currentAnimation = null;
                runner = null;
                return;
            }
        }
        context.setProgress(animationNanos);
        Pose pose = runner.evaluate();
        model.applyPose(pose);
    }
}
