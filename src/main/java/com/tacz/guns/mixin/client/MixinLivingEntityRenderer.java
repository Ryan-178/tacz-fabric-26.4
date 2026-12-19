package com.tacz.guns.mixin.client;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.render.GunThirdPersonState;
import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 每帧把「主手持枪 + 姿态动画名 + 瞄准进度」写进 RenderState。
 *
 * <p>只做数据搬运，真正的骨骼旋转在 {@link MixinHumanoidModel}。</p>
 */
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void tacz$extractGunPose(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (!(state instanceof GunThirdPersonState gunState)) {
            return;
        }
        ItemStack stack = entity.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            gunState.tacz$setGunPose(null, 0.0F);
            gunState.tacz$setGunOwner(null);
            return;
        }
        GunDisplayInstance display = TimelessAPI.getGunDisplay(stack).orElse(null);
        String animation = display == null ? null : display.getThirdPersonAnimation();
        float aiming = IGunOperator.fromLivingEntity(entity).getSynAimingProgress();
        gunState.tacz$setGunPose(animation, aiming);
        gunState.tacz$setGunOwner(entity);
    }
}