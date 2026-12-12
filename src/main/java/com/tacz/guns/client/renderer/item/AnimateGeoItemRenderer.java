package com.tacz.guns.client.renderer.item;

import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;

/**
 * 枪械物品渲染器的动画侧接口（最小占位）。
 *
 * <p>1.20.1 版继承 GeckoLib 的 {@code GeoItemRenderer}，靠它拿到动画控制器；
 * 26.4 的物品渲染改成 {@code ItemModel}/{@code SpecialModelRenderer}，没有「渲染器实例」这个概念。
 * 这里保留这个类型，让玩法层「如果当前物品的渲染器是这个，就触发一次动画」的判断能编译；
 * 真正的动画触发改由 {@code GunDisplayInstance} 上的状态机驱动（见 MIGRATION.md §4.28）。</p>
 */
public abstract class AnimateGeoItemRenderer<T, S> {
    /** 该渲染器绑定的动画状态机。 */
    public abstract AnimationStateMachine<?> getAnimationStateMachine();

    /** 触发一次动画。 */
    public void triggerAnimation(net.minecraft.world.item.ItemStack stack, String animation) {
        getAnimationStateMachine().trigger(animation);
    }

    /** 收枪动画时长（毫秒）。 */
    public long getPutAwayTime(net.minecraft.world.item.ItemStack stack) {
        return 0L;
    }

    /** 尝试退出（收枪动画播完）；无动画时直接结束。 */
    public void tryExit(net.minecraft.world.item.ItemStack stack, long putAwayTime) {
    }
}
