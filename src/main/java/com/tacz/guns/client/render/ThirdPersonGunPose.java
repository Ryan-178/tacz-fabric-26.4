package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 第三人称枪械的姿势计算。
 *
 * <p>原版 {@code ItemInHandLayer} 给手持物品摆的是「竖直长剑」矩阵：
 * {@code translateToHand} → 绕 X -90° → 绕 Y 180° → 沿手臂方向下移 0.625 格到掌心。
 * 枪模的枪管本来就朝 -Z、握把在 {@code thirdperson_hand} 骨骼上，直接套这个旋转会把枪竖起来。</p>
 *
 * <p>所以分两步走：</p>
 * <ol>
 *   <li>{@link #applyHandGrip}：借用原版整条矩阵链（含挥手、潜行、瞄准时手臂的摆动）算出<b>掌心位置</b>，
 *       只保留平移，丢掉旋转；</li>
 *   <li>{@link #applyOrientation}：在 SBM 模型空间（+Y 上、-Z 前、+X 右）里把枪口摆到实体视线方向
 *       （头部俯仰 + 偏航），再翻到实体渲染帧（+Y 下、-Z 前、-X 右）。</li>
 * </ol>
 * <p>随后 {@code BedrockSpecialRenderer.submitThirdPersonGun} 乘 {@code thirdperson_hand} 的逆矩阵，
 * 把握把点对准掌心并按 display 配置缩放。</p>
 */
public final class ThirdPersonGunPose {
    /** 原版 {@code ItemInHandLayer} 里手心相对手腕沿手臂方向的下移量（格）。 */
    private static final float PALM_ALONG_ARM = 0.625F;
    /** 原版手心相对手臂轴线的微小侧向/前向偏移（格）。 */
    private static final float PALM_SIDE = 1.0F / 16.0F;
    private static final float PALM_FORWARD = 0.125F;

    private ThirdPersonGunPose() {
    }

    /**
     * 把 PoseStack 的平移摆到掌心（实体渲染帧坐标）。
     * 不保留任何旋转：朝向由 {@link #applyOrientation} 统一负责。
     */
    @SuppressWarnings("unchecked")
    public static void applyHandGrip(PoseStack poseStack, ArmedModel<?> model,
                                     ArmedEntityRenderState state, HumanoidArm arm) {
        Matrix4f base = new Matrix4f(poseStack.last().pose());
        ((ArmedModel<ArmedEntityRenderState>) (Object) model).translateToHand(state, arm, poseStack);
        // 与 ItemInHandLayer.submitArmWithItem 完全一致的剑式手持链，只为了得到最终平移量。
        poseStack.rotate(new Quaternionf().rotateX((float) Math.toRadians(-90.0F)));
        poseStack.rotate(new Quaternionf().rotateY((float) Math.toRadians(180.0F)));
        boolean left = arm == HumanoidArm.LEFT;
        poseStack.translate((left ? -1.0F : 1.0F) * PALM_SIDE, PALM_FORWARD, -PALM_ALONG_ARM);
        Matrix4f after = new Matrix4f(poseStack.last().pose());
        Vector3f grip = new Matrix4f(base).invert().mul(after).getTranslation(new Vector3f());
        // 回到实体坐标系，只保留掌心位置。
        poseStack.last().pose().set(base);
        poseStack.translate(grip.x, grip.y, grip.z);
    }

    /**
     * 摆正枪的朝向：枪管指向实体视线方向。
     *
     * <p>坐标系转换：SBM 模型空间是「+Y 上、-Z 前、+X 右」（第一人称已在用同一约定），
     * 实体渲染帧是 {@code scale(-1,-1,1)} 之后的「+Y 下、-Z 前、-X 右」，
     * 两者差一个绕 Z 的 180° 旋转。旋转顺序（右乘）：
     * {@code Rz180 · Ry(-yawDelta) · Rx(-pitch)}。</p>
     */
    public static void applyOrientation(PoseStack poseStack, ArmedEntityRenderState state) {
        float pitchRad = state.xRot * Mth.DEG_TO_RAD;
        // 26.4 的 LivingEntityRenderState.yRot 已经是「头部相对身体的偏航差」(headYaw - bodyRot)，
        // 不是实体绝对偏航；bodyRot 才是世界偏航（setupRotations 已按它转过）。
        float yawDeltaRad = state.yRot * Mth.DEG_TO_RAD;
        poseStack.rotate(new Quaternionf().rotateZ((float) Math.PI));
        poseStack.rotate(new Quaternionf().rotateY(-yawDeltaRad));
        poseStack.rotate(new Quaternionf().rotateX(-pitchRad));
    }
}