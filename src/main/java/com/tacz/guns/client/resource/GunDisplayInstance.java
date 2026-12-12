package com.tacz.guns.client.resource;

import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;

/**
 * <b>M5 占位类。</b>真正的实现（942 行：枪模、瞄具、热成像、音效、动画状态机）在客户端渲染阶段迁移。
 *
 * <p>服务端代码里只有 {@code TimelessAPI} 与少数物品类把它当作“显示数据的类型”使用，
 * 从不解引用，因此这里保留一个空壳即可让服务端编译通过，也不会被服务端加载出客户端类。</p>
 */
public class GunDisplayInstance {
    /** 该枪模对应的动画状态机；同一个 display 实例共享一台，供客户端玩法层触发动画。 */
    private final AnimationStateMachine<?> animationStateMachine = new AnimationStateMachine<>();

    public GunDisplayInstance() {
    }

    public AnimationStateMachine<?> getAnimationStateMachine() {
        return animationStateMachine;
    }

    public float getIronZoom() {
        return 1.0F;
    }
}
