package com.tacz.guns.fabric.port;

/**
 * Forge {@code IClientItemExtensions} 的占位接口。
 *
 * <p>原版用它给物品挂自定义的 {@code BlockEntityWithoutLevelRenderer}（枪模的第一人称/物品栏渲染）。
 * 26.4 的物品渲染走 {@code ItemStackRenderState} 与 {@code SpecialModelRenderer}，等 M5 再按新 API 实现。</p>
 */
public interface IClientItemExtensions {
}
