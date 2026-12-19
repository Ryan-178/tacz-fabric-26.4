package com.tacz.guns.mixin.client;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.render.GunThirdPersonState;
import com.tacz.guns.client.render.ThirdPersonGunPose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家手持层重写了 {@code submitArmWithItem}，父类注入拦不到，所以要单独拦一次。
 * 姿势算法与 {@link MixinItemInHandLayer} 一致，见 {@link ThirdPersonGunPose}。
 */
@Mixin(PlayerItemInHandLayer.class)
public class MixinPlayerItemInHandLayer {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void tacz$renderGunInThirdPerson(AvatarRenderState state, ItemStackRenderState itemState, ItemStack stack,
                                             HumanoidArm arm, PoseStack poseStack, SubmitNodeCollector collector,
                                             int light, CallbackInfo ci) {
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