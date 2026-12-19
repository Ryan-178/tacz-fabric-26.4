package com.tacz.guns.mixin.client;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.render.GunThirdPersonState;
import com.tacz.guns.client.render.ThirdPersonGunPose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第三人称枪械改用「掌心位置 + 视线朝向」的姿势绘制，替换原版剑式手持矩阵。
 *
 * <p>原版 {@code submitArmWithItem} 的矩阵是 {@code translateToHand} + 绕 X -90° + 绕 Y 180°，
 * 那是给竖直剑模型用的；枪模的枪管本来就朝 -Z，套上剑矩阵会竖起来。这里取消原版绘制，改成：</p>
 * <ol>
 *   <li>{@link ThirdPersonGunPose#applyHandGrip} 用原版整条链算出掌心位置（只取平移）；</li>
 *   <li>{@link ThirdPersonGunPose#applyOrientation} 把枪口摆到实体视线方向；</li>
 *   <li>交给 {@code BedrockSpecialRenderer.submitThirdPersonGun} 把握把点对准掌心并画模型/配件/火光/抛壳。</li>
 * </ol>
 */
@Mixin(ItemInHandLayer.class)
public class MixinItemInHandLayer {

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void tacz$renderGunInThirdPerson(ArmedEntityRenderState state, ItemStackRenderState itemState,
                                             ItemStack stack, HumanoidArm arm, PoseStack poseStack,
                                             SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (state == null || itemState == null || stack == null || stack.isEmpty()) {
            return;
        }
        if (!(stack.getItem() instanceof IGun)) {
            return;
        }
        if (arm != HumanoidArm.RIGHT) {
            // 副手不再重复画一把枪。
            ci.cancel();
            return;
        }
        poseStack.pushPose();
        ArmedModel<?> parentModel = (ArmedModel<?>) ((net.minecraft.client.renderer.entity.layers.RenderLayer<?, ?>) (Object) this).getParentModel();
        ThirdPersonGunPose.applyHandGrip(poseStack, parentModel, state, arm);
        ThirdPersonGunPose.applyOrientation(poseStack, state);
        com.tacz.guns.client.render.BedrockSpecialRenderer.submitThirdPersonGun(
                poseStack, collector, light, stack,
                state instanceof GunThirdPersonState gunState ? gunState.tacz$getGunOwner() : null);
        poseStack.popPose();
        ci.cancel();
    }
}