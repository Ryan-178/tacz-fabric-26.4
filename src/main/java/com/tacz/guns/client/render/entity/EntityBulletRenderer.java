package com.tacz.guns.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 子弹实体渲染器，对应上游 1.20.1 的 {@code EntityBulletRenderer}。
 *
 * <p>26.4 之前子弹没有注册任何渲染器：一旦真把子弹打出去，{@code EntityRenderDispatcher.shouldRender}
 * 就会对空渲染器直接 NPE 崩掉整个客户端（此前一直「打不出子弹」，所以这个洞从没暴露过）。
 * 这里按 26.4 的两段式管线（extract → submit）重写：</p>
 * <ul>
 *   <li>普通弹不画本体（原版 TACZ 也只画曳光弹，命中特效由粒子/贴花表现）；</li>
 *   <li>曳光弹（弹药带 {@code tracer} 标记或覆盖了颜色）在弹道上画一条 {@code energySwirl}
 *       叠加发光的长条，宽度随距离略放大，长度约为速度的 0.85 倍，贴着弹体尾迹；
 *       用两片正交的 ribbon 代替模型，任何观察角度都看得到，且不依赖 bedrock 模型资源。</li>
 * </ul>
 */
public class EntityBulletRenderer extends EntityRenderer<EntityKineticBullet, EntityBulletRenderer.BulletRenderState> {
    /** 与原版 TACZ 内置曳光模型同一张贴图（assets/tacz/textures/entity/basic_bullet.png）。 */
    private static final Identifier BULLET_TEXTURE = Identifier.fromNamespaceAndPath("tacz", "textures/entity/basic_bullet.png");
    private static final float[] DEFAULT_TRACER_COLOR = {1.0F, 0.82F, 0.42F};

    public EntityBulletRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static class BulletRenderState extends EntityRenderState {
        public boolean tracer;
        public float widthScale = 1.0F;
        public float trailLength;
        public float yaw;
        public float pitch;
        public float red = 1.0F;
        public float green = 0.82F;
        public float blue = 0.42F;
    }

    @Override
    public BulletRenderState createRenderState() {
        return new BulletRenderState();
    }

    @Override
    public void extractRenderState(EntityKineticBullet bullet, BulletRenderState state, float partialTick) {
        super.extractRenderState(bullet, state, partialTick);
        state.tracer = bullet.isTracerAmmo();
        state.widthScale = Math.max(0.05F, bullet.getTracerSizeOverride());
        Vec3 motion = bullet.getDeltaMovement();
        state.trailLength = (float) (0.85D * motion.length());
        state.yaw = Mth.lerp(partialTick, bullet.yRotO, bullet.getYRot());
        state.pitch = Mth.lerp(partialTick, bullet.xRotO, bullet.getXRot());
        float[] color = bullet.getTracerColorOverride().orElse(DEFAULT_TRACER_COLOR);
        if (color != null && color.length >= 3) {
            state.red = color[0];
            state.green = color[1];
            state.blue = color[2];
        }
    }

    @Override
    public void submit(BulletRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.tracer || state.trailLength <= 0.02F) {
            return;
        }
        // 离镜头太近（刚从枪口出来）不画，避免长条糊在屏幕中央。
        if (state.distanceToCameraSq < 1.0D) {
            return;
        }
        float width = 0.005F * state.widthScale * (float) Math.max(1.0D, Math.sqrt(state.distanceToCameraSq) / 3.5D);
        float length = state.trailLength;
        int ir = clamp255(state.red);
        int ig = clamp255(state.green);
        int ib = clamp255(state.blue);

        poseStack.pushPose();
        poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(state.yaw - 180.0F)));
        poseStack.rotate(new Quaternionf().rotationX((float) Math.toRadians(state.pitch)));
        poseStack.translate(0.0F, -0.2F, length * 0.5F);
        poseStack.scale(width, width, length);

        RenderType renderType = RenderTypes.energySwirl(BULLET_TEXTURE, 15.0F, 15.0F);
        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            int light = state.lightCoords;
            // 水平片（y=0）
            vertex(pose, consumer, -0.5F, 0.0F, 0.5F, 0.0F, 1.0F, ir, ig, ib, light);
            vertex(pose, consumer, 0.5F, 0.0F, 0.5F, 1.0F, 1.0F, ir, ig, ib, light);
            vertex(pose, consumer, 0.5F, 0.0F, -0.5F, 1.0F, 0.0F, ir, ig, ib, light);
            vertex(pose, consumer, -0.5F, 0.0F, -0.5F, 0.0F, 0.0F, ir, ig, ib, light);
            // 竖直片（x=0）
            vertex(pose, consumer, 0.0F, -0.5F, 0.5F, 0.0F, 1.0F, ir, ig, ib, light);
            vertex(pose, consumer, 0.0F, 0.5F, 0.5F, 1.0F, 1.0F, ir, ig, ib, light);
            vertex(pose, consumer, 0.0F, 0.5F, -0.5F, 1.0F, 0.0F, ir, ig, ib, light);
            vertex(pose, consumer, 0.0F, -0.5F, -0.5F, 0.0F, 0.0F, ir, ig, ib, light);
        });
        poseStack.popPose();
    }

    private static int clamp255(float channel) {
        return Math.max(0, Math.min(255, (int) (channel * 255.0F)));
    }

    private static void vertex(com.mojang.blaze3d.vertex.PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer consumer,
                               float x, float y, float z, float u, float v, int r, int g, int b, int light) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0.0F, 0.0F, 1.0F);
    }
}
