package com.tacz.guns.client.animation.third;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/**
 * 第三人称持枪姿态。
 *
 * <p>26.4 的玩家/人形模型改成了 RenderState 驱动：{@code HumanoidModel#setupAnim(HumanoidRenderState)}
 * 里拿不到实体本身，因此由 {@code LivingEntityRenderer#extractRenderState} 阶段把姿态所需的数据
 * （动画名、瞄准进度）写进 RenderState，本接口只在 setupAnim 阶段对四肢做旋转。</p>
 *
 * <p>每个方法拿到的 {@code rightArm/leftArm/body/head} 已经是原版摆好的姿势，
 * 实现方应当在原值的基础上覆盖，而不是直接清零。</p>
 */
public interface IThirdPersonAnimation {
    /** 第三人称：主手持有枪械、未瞄准时。 */
    void animateGunHold(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head);

    /** 第三人称：瞄准时，{@code aimProgress} 为 0~1 的开镜进度。 */
    void animateGunAim(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head, float aimProgress);
}