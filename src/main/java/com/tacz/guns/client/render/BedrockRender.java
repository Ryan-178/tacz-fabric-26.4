package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 26.4 渲染管线的桥。
 *
 * <p>1.20.1 的写法是 {@code bufferSource.getBuffer(renderType)} 拿到一个 {@link VertexConsumer} 直接画；
 * 26.4 取消了 {@code MultiBufferSource}，改由 {@link SubmitNodeCollector#submitCustomGeometry} 提交一段
 * 「给定 {@code Pose} 与 {@code VertexConsumer} 的绘制回调」，由渲染器统一排序后执行。</p>
 *
 * <p>骨骼模型的所有绘制入口都要求 {@link PoseStack}，而回调只给 {@code Pose}，
 * 所以这里复制一份只含该 Pose 的临时栈传下去——与原版 {@code submitModelPart} 的做法一致。</p>
 */
public final class BedrockRender {
    private BedrockRender() {
    }

    @FunctionalInterface
    public interface Drawer {
        void draw(PoseStack poseStack, VertexConsumer consumer);
    }

    public static void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType renderType, Drawer drawer) {
        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            PoseStack tmp = new PoseStack();
            tmp.last().set(pose);
            drawer.draw(tmp, consumer);
        });
    }
}
