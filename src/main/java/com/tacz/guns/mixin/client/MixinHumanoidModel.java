package com.tacz.guns.mixin.client;

import com.tacz.guns.client.animation.third.IThirdPersonAnimation;
import com.tacz.guns.client.animation.third.ThirdPersonManager;
import com.tacz.guns.client.render.GunThirdPersonState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 人形模型摆完原版姿势后，如果主手拿的是枪，再叠一层持枪/瞄准姿态。
 *
 * <p>注入点放在 RETURN：原版已经把 {@code rightArm/leftArm/body/head} 按走路、挥臂、
 * 举盾等状态算好，这里直接覆盖对应轴即可，不会和原版逻辑打架。</p>
 */
@Mixin(HumanoidModel.class)
public class MixinHumanoidModel {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("RETURN"))
    private void tacz$applyGunPose(HumanoidRenderState state, CallbackInfo ci) {
        if (!(state instanceof GunThirdPersonState gunState)) {
            return;
        }
        String animationName = gunState.tacz$getGunAnimation();
        if (animationName == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        HumanoidModel<HumanoidRenderState> self = (HumanoidModel<HumanoidRenderState>) (Object) this;
        IThirdPersonAnimation animation = ThirdPersonManager.getAnimation(animationName);
        float aiming = gunState.tacz$getGunAimingProgress();
        if (aiming <= 0.0F) {
            animation.animateGunHold(null, self.rightArm, self.leftArm, self.body, self.head);
        } else {
            animation.animateGunAim(null, self.rightArm, self.leftArm, self.body, self.head, Math.min(1.0F, aiming));
        }
    }
}