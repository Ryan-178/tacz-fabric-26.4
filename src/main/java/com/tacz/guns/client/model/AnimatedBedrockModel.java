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
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(modelId);
        if (model == null) {
            return null;
        }
        Map<String, BedrockAnimation> byName = new HashMap<>();
        List<BedrockAnimation> list = animationId == null ? null
                : BedrockAnimationResourceSet.getInstance().getAnimations(animationId);
        if (list == null) {
            list = BedrockAnimationResourceSet.getInstance().getAnimations(modelId);
        }
        if (list != null) {
            for (BedrockAnimation animation : list) {
                byName.put(animation.getName(), animation);
            }
        }
        return new AnimatedBedrockModel(model, Collections.unmodifiableMap(byName));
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
            model.applyPose(staticRunner.evaluate());
            this.context = staticContext;
            this.runner = staticRunner;
            this.animationNanos = 0L;
            this.lastTickNanos = System.nanoTime();
            this.looping = true;
            this.currentAnimation = animationName;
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
