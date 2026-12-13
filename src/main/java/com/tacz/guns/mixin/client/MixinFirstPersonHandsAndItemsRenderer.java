package com.tacz.guns.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.render.GunFirstPersonRenderer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 手持枪时接管第一人称的手与物品绘制。
 *
 * <p>{@code submitHandsWithItems} 是整个第一人称绘制的唯一 public 入口，内部
 * {@code submitArmWithItem} 等方法都是 private，所以只能在 HEAD 处判断并取消。</p>
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class MixinFirstPersonHandsAndItemsRenderer {

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void tacz$replaceWithGun(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                     PlayerRenderState playerRenderState,
                                     FirstPersonHandsAndItemsRenderState itemRenderState, CallbackInfo ci) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        // 26.4 删掉了 LightTexture，直接用「天光+块光都满」的打包值。
        int light = 0xF000F0;
        if (GunFirstPersonRenderer.submit(poseStack, collector, light)) {
            ci.cancel();
        }
    }
}
