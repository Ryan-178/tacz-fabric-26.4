package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 26.4 世界坐标系下提交任意物品模型（展示柜、挂板、雕像用）。
 *
 * <p>1.20.1 是 {@code ItemRenderer.renderStatic(stack, ...)}，26.4 拆成
 * {@code ItemModelResolver.updateForTopItem -> ItemStackRenderState.submit}。
 * 每次调用新建一个 RenderState 即可：它只是薄薄一层「当前模型要画哪些层」的数据，
 * 不涉及显存分配；真正开销在模型解析，而模型是缓存好的。</p>
 */
public final class WorldItemSubmitter {
    private WorldItemSubmitter() {
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ItemStack stack,
                              ItemDisplayContext context, Level level, int light, int overlay) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ItemStackRenderState renderState = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver()
                .updateForTopItem(renderState, stack, context, level, null, 0);
        if (renderState.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        renderState.submit(poseStack, collector, light, overlay, 0);
        poseStack.popPose();
    }
}