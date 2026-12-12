package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * 26.4 的 {@link VertexConsumer} 换成了流式写法（addVertex + setColor/setUv/setUv2/setNormal），
 * 1.20.1 那种一次传 13 个参数的 {@code vertex(...)} 已经不存在。
 *
 * <p>骨骼立方体的几何生成代码到处是 13 参调用，这里提供一个等价封装，避免逐处手改成链式。</p>
 */
public final class VertexHelper {
    private VertexHelper() {
    }

    /**
     * 等价于 1.20.1 的
     * {@code consumer.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz).endVertex()}。
     */
    public static void vertex(VertexConsumer consumer, float x, float y, float z,
                              float r, float g, float b, float a,
                              float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
        consumer.addVertex(x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setUv1(overlay & 0xFFFF, (overlay >>> 16) & 0xFFFF)
                .setUv2(light & 0xFFFF, (light >>> 16) & 0xFFFF)
                .setNormal(nx, ny, nz);
    }
}
