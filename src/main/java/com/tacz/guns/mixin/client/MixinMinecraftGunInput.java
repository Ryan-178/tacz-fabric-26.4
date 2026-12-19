package com.tacz.guns.mixin.client;

import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「左键」从原版挥击/挖掘上摘掉：手里拿枪时不让原版破坏方块、不挥手臂。
 *
 * <p>开火本身由 {@code ShootKeyTick} 每 tick 按扳机状态与 FireMode 判定（与上游 ShootKey 一致），
 * 这里不再直接调用 {@code shoot()}，否则点击事件与每 tick 轮询会各打一枪（半自动会变成点一下两发）。</p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftGunInput {
    @Shadow
    public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void tacz$onStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (player == null) {
            return;
        }
        if (IGun.getIGunOrNull(player.getMainHandItem()) == null) {
            return;
        }
        // 记下这次按下（快速单击也不会因轮询错过），并吃掉原版攻击：拿枪时左键不挖方块、不挥手。
        com.tacz.guns.client.input.ShootKeyTick.onGunClick();
        cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void tacz$onContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (!leftClick || player == null) {
            return;
        }
        if (IGun.getIGunOrNull(player.getMainHandItem()) == null) {
            return;
        }
        ci.cancel();
    }
}
