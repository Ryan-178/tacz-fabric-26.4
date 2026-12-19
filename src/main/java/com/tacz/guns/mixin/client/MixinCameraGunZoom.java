package com.tacz.guns.mixin.client;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.util.math.Easing;
import com.tacz.guns.util.math.MathUtil;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 开镜时按瞄准进度和瞄具倍率缩放世界 FOV。 */
@Mixin(Camera.class)
public abstract class MixinCameraGunZoom {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void tacz$applyGunZoom(float partialTick, CallbackInfoReturnable<Float> cir) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IGun gun)) {
            return;
        }
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        float progress = operator.getClientAimingProgress(partialTick);
        if (progress <= 0.001f) {
            return;
        }
        float zoom = gun.getAimingZoom(stack);
        if (zoom <= 1.001f) {
            return;
        }
        float eased = (float) Easing.easeInExpo(progress);
        double magnification = 1.0 + (zoom - 1.0) * eased;
        double base = cir.getReturnValue();
        cir.setReturnValue((float) MathUtil.magnificationToFov(magnification, base));
    }
}
