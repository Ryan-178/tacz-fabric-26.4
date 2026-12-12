package com.tacz.guns.api.client.animation.statemachine;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * 枪械动画状态机（最小可用版）。
 *
 * <p>1.20.1 的原实现把「动画状态图」交给 {@code AnimationController}（mae 关键帧引擎）驱动，
 * 由它算出每个骨骼的当前姿态。26.4 迁移的第一阶段先保留<b>状态语义</b>：谁来触发、当前在播什么、
 * 什么时候播完。骨骼姿态的求值与提交留在后续（见 MIGRATION.md §4.28 的遗留项），
 * 这样射击/换弹的逻辑链路可以先跑通，动画表现之后再接上，不会互相阻塞。</p>
 *
 * <p>状态机是纯逻辑对象，不持有 GL 资源，可以在客户端线程外安全地读写当前状态字符串。</p>
 */
public class AnimationStateMachine<T> {
    private volatile String currentAnimation = "";
    private volatile long animationStartTime = -1L;
    private volatile long animationEndTime = -1L;
    private volatile boolean initialized;
    @Nullable
    private volatile T context;

    public AnimationStateMachine() {
    }

    /** 触发一次动画。{@code condition} 取自 {@link GunAnimationConstant}。 */
    public void trigger(String condition) {
        this.currentAnimation = condition;
        this.animationStartTime = System.currentTimeMillis();
        this.animationEndTime = -1L;
    }

    /** 每 tick 推进（当前只用来判定动画是否自然结束）。 */
    public void update() {
        if (animationEndTime > 0 && System.currentTimeMillis() > animationEndTime) {
            currentAnimation = "";
            animationEndTime = -1L;
        }
    }

    /** 每帧推进（与 tick 分开，留给之后的骨骼插值）。 */
    public void visualUpdate() {
        update();
    }

    public void initialize() {
        initialized = true;
    }

    public void exit() {
        initialized = false;
        currentAnimation = "";
    }

    public boolean isInitialized() {
        return initialized;
    }

    /** 当前播放的动画名，没有在播时返回空串。 */
    public String getCurrentAnimation() {
        return currentAnimation;
    }

    public long getAnimationStartTime() {
        return animationStartTime;
    }

    @Nullable
    public T getContext() {
        return context;
    }

    public void setContext(@Nullable T context) {
        this.context = context;
    }

    public void processContextIfExist(Consumer<T> consumer) {
        T local = context;
        if (local != null) {
            consumer.accept(local);
        }
    }

    public void setExitingTime(long keepTime) {
        this.animationEndTime = System.currentTimeMillis() + keepTime;
    }

    public long getExitingTime() {
        return animationEndTime;
    }
}
