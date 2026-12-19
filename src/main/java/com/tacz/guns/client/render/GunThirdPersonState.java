package com.tacz.guns.client.render;

/**
 * 挂在 {@code LivingEntityRenderState} 上的枪械第三人称姿态数据。
 *
 * <p>26.4 的模型 {@code setupAnim} 只拿得到 RenderState，拿不到实体，
 * 因此由 {@code LivingEntityRenderer#extractRenderState} 把「拿的什么枪、动画名、瞄准进度」
 * 预先写进这里，{@code HumanoidModel#setupAnim} 再读出来摆姿势。</p>
 */
public interface GunThirdPersonState {
    /** 写入姿态数据；{@code animation == null} 表示当前没拿枪。 */
    void tacz$setGunPose(String animation, float aimingProgress);

    /** 姿态动画名，{@code null} 表示没拿枪。 */
    String tacz$getGunAnimation();

    /** 瞄准进度 0~1。 */
    float tacz$getGunAimingProgress();

    /** 记下持有枪械的实体（枪口火光、抛壳要按射手查状态），用弱引用防止渲染状态拖住实体。 */
    void tacz$setGunOwner(@org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity owner);

    @org.jetbrains.annotations.Nullable
    net.minecraft.world.entity.LivingEntity tacz$getGunOwner();
}