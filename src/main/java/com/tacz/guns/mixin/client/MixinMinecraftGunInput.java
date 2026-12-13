package com.tacz.guns.mixin.client;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「左键」接到枪械开火上。
 *
 * <p>手里拿的是枪时，原版的挥击/挖掘要完全让位：不破坏方块、不挥手臂，直接转成开火。
 * 26.4 的两个入口仍是 {@code startAttack}（点一下）和 {@code continueAttack}（按住）。</p>
 *
 * <p>单发武器只在按下瞬间打一发，全自动武器在按住期间由 {@code continueAttack} 持续尝试，
 * 射速由服务端同步回来的 {@code shootCoolDown} 控制，客户端这里不做节流。</p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftGunInput {
    @Shadow
    public LocalPlayer player;

    /** 开火成功后播一次后坐力动画；模型按手持物品的 bedrock id 取。 */
    private void tacz$playShootAnimation() {
        if (player == null) {
            return;
        }
        // 模型与动画都以枪包 display json 为准：模型是 tacz:gun/ak47_geo，动画文件是 tacz:ak47，两者不同名。
        com.tacz.guns.client.resource.GunDisplayInstance display =
                com.tacz.guns.api.TimelessAPI.getGunDisplay(player.getMainHandItem()).orElse(null);
        if (display == null || display.getModel() == null) {
            return;
        }
        com.tacz.guns.client.model.AnimatedBedrockModel model =
                com.tacz.guns.client.model.AnimatedBedrockModel.of(display.getModel(), display.getAnimation());
        if (model == null) {
            return;
        }
        com.tacz.guns.client.model.AnimatedModelCache.put(display.getModel(), model);
        model.play("shoot", false);
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void tacz$onStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (player == null) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(player.getMainHandItem());
        if (gun == null) {
            return;
        }
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        ShootResult result = operator.shoot();
        if (result == ShootResult.SUCCESS) {
            tacz$playShootAnimation();
        }
        // 无论成败都吃掉这次点击：拿枪时左键不应该去挖方块。
        cir.setReturnValue(result == ShootResult.SUCCESS);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void tacz$onContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (!leftClick || player == null) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(player.getMainHandItem());
        if (gun == null) {
            return;
        }
        if (IClientPlayerGunOperator.fromLocalPlayer(player).shoot() == ShootResult.SUCCESS) {
            tacz$playShootAnimation();
        }
        ci.cancel();
    }
}
