package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.LaserConfig;
import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.AnimatedBedrockModel;
import com.tacz.guns.client.model.AnimatedModelCache;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.Locale;

/**
 * 把已装的配件画到枪上。
 *
 * <p>枪的 bedrock 模型里给每个槽位留了一个定位骨骼：{@code scope_pos}、{@code muzzle_pos}、
 * {@code stock_pos}、{@code grip_pos}、{@code extended_mag_pos}、{@code laser_pos}，还有一套
 * {@code *_default} 表示「没装配件时长这样」。1.20.1 是在 {@code BedrockGunModel} 里挂
 * functional renderer 做的（{@code AttachmentRender}）：定位骨骼本身不画，改成在它的变换下
 * 画配件自己的模型，同时把 {@code *_default} 藏起来。</p>
 *
 * <p>26.4 没有 MultiBufferSource，配件只能各自提交一段自定义几何（贴图不同，不能合并）。
 * 这里沿用同一套思路：取定位骨骼的全局变换，乘到当前 Pose 上，再画配件模型。</p>
 */
public final class GunAttachmentRenderer {
    private GunAttachmentRenderer() {
    }

    /** 需要跟着枪一起画的槽位。NONE 只是占位，跳过。 */
    /** 开关：挂点坐标系对齐之后再打开。 */
    private static final boolean ENABLED = true;

    private static final AttachmentType[] RENDER_TYPES = {
            AttachmentType.SCOPE,
            AttachmentType.MUZZLE,
            AttachmentType.STOCK,
            AttachmentType.GRIP,
            AttachmentType.EXTENDED_MAG,
            AttachmentType.LASER
    };

    /**
     * 提交枪上所有配件的几何。
     *
     * @param gunStack  枪物品
     * @param gunModel  这把枪的模型（用来找定位骨骼、隐藏默认件）
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ItemStack gunStack,
                              BedrockModel gunModel, int light, int overlay) {
        if (!ENABLED) {
            return;
        }
        if (gunStack == null || gunStack.isEmpty() || gunModel == null) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) {
            return;
        }
        for (AttachmentType type : RENDER_TYPES) {
            ItemStack attachment = gun.getAttachment(gunStack, type);
            boolean installed = attachment != null && !attachment.isEmpty();
            String key = type.name().toLowerCase(Locale.US);
            // 装了配件就藏掉「默认件」（muzzle_default / stock_default …），没装则保持原样。
            BedrockBone defaultBone = gunModel.getBone(key + "_default");
            boolean defaultWasVisible = defaultBone != null && defaultBone.visible;
            if (defaultBone != null && installed) {
                defaultBone.visible = false;
            }
            try {
                if (installed) {
                    submitOne(poseStack, collector, gunModel, gunStack, attachment, type, key, light, overlay);
                }
            } finally {
                if (defaultBone != null) {
                    defaultBone.visible = defaultWasVisible;
                }
            }
        }
    }

    private static void submitOne(PoseStack poseStack, SubmitNodeCollector collector, BedrockModel gunModel,
                                  ItemStack gunStack, ItemStack attachment, AttachmentType type, String key,
                                  int light, int overlay) {
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
        if (iAttachment == null) {
            return;
        }
        Identifier attachmentId = iAttachment.getAttachmentId(attachment);
        ClientAttachmentIndex index = TimelessAPI.getClientAttachmentIndex(attachmentId).orElse(null);
        if (index == null) {
            return;
        }
        Identifier modelId = index.getDisplay() == null ? null : index.getDisplay().getModel();
        Identifier textureId = index.getDisplay() == null ? null : index.getDisplay().getTexture();
        if (modelId == null || textureId == null) {
            return;
        }
        AnimatedBedrockModel animated = AnimatedModelCache.get(modelId);
        if (animated == null) {
            return;
        }
        BedrockBone node = gunModel.getBone(key + "_pos");
        if (node == null) {
            com.tacz.guns.GunMod.LOGGER.info("[att] no mount bone {} in {}", key + "_pos", gunModel);
            return;
        }
        RenderType renderType = RenderTypes.entityCutout(
                BedrockModelIds.toTextureFile(textureId), false);
        // 挂点变换：getGlobalTransform() 从根到叶依次 平移→旋转→缩放 右乘，与模型渲染顺序一致。
        // （旧版该函数从叶往根、且顺序写反，算出的挂点飞到一米开外，才会看到「瞄具糊成一团黑」。）
        Matrix4f mount = node.getGlobalTransform();
        BedrockModel attachmentModel = animated.getModel();
        BedrockRender.submit(collector, poseStack, renderType, (pose, consumer) -> {
            pose.pushPose();
            pose.last().pose().mul(mount);
            // 配件挂点只有位移和旋转（没有非等比缩放），法线矩阵取其旋转部分即可。
            pose.last().normal().mul(new org.joml.Matrix3f(mount));
            attachmentModel.renderToBuffer(pose, consumer, light, overlay);
            pose.popPose();
        });
        if (type == AttachmentType.LASER) {
            submitLaserBeam(poseStack, collector, mount, attachmentModel, index.getDisplay(), attachment);
        }
        // 配件 display 的 text_show（如全息瞄具上的弹药计数/测距）。
        GunTextShowRenderer.submitAttachment(poseStack, collector, attachmentModel, mount, index.getDisplay(), gunStack);
    }

    private static void submitLaserBeam(PoseStack poseStack, SubmitNodeCollector collector, Matrix4f mount,
                                        BedrockModel attachmentModel, GunDisplayInstance display, ItemStack attachment) {
        if (display == null || display.getLaserConfig() == null) {
            return;
        }
        BedrockBone beam = attachmentModel.getBone("laser_beam");
        if (beam == null) {
            return;
        }
        LaserConfig config = display.getLaserConfig();
        int color = config.getDefaultColor();
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
        if (iAttachment != null && iAttachment.hasCustomLaserColor(attachment)) {
            color = iAttachment.getLaserColor(attachment);
        }
        final int beamColor = color;
        Matrix4f transform = new Matrix4f(mount).mul(beam.getGlobalTransform());
        float length = Math.max(0.01F, config.getLength());
        float halfWidth = Math.max(0.001F, config.getWidth()) * 0.5F;
        boolean fade = RenderConfig.ENABLE_LASER_FADE_OUT.get();
        Identifier texture = Identifier.fromNamespaceAndPath("tacz", "textures/entity/beam.png");
        RenderType renderType = RenderTypes.entityTranslucentEmissive(texture);
        BedrockRender.submit(collector, poseStack, renderType, (pose, consumer) -> {
            pose.pushPose();
            pose.last().pose().mul(transform);
            pose.last().normal().mul(new org.joml.Matrix3f(transform));
            emitBeam(pose, consumer, length, halfWidth, beamColor, fade);
            pose.popPose();
        });
    }

    private static void emitBeam(PoseStack pose, VertexConsumer consumer, float length, float hw,
                                 int color, boolean fade) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int endAlpha = fade ? 0 : 255;
        int light = 0xF000F0;
        // 四片沿枪管轴拼成的十字光束，与上游 BeamRenderer.stringVertex 的四个面一致。
        beamQuad(pose, consumer, -hw, -hw, hw, -hw, length, r, g, b, endAlpha, light);
        beamQuad(pose, consumer, -hw, hw, hw, hw, length, r, g, b, endAlpha, light);
        beamQuad(pose, consumer, hw, -hw, hw, hw, length, r, g, b, endAlpha, light);
        beamQuad(pose, consumer, -hw, -hw, -hw, hw, length, r, g, b, endAlpha, light);
    }

    private static void beamQuad(PoseStack pose, VertexConsumer c, float x0, float y0, float x1, float y1,
                                 float length, int r, int g, int b, int endAlpha, int light) {
        beamFace(pose, c, x0, y0, x1, y1, length, r, g, b, endAlpha, light, false);
        beamFace(pose, c, x0, y0, x1, y1, length, r, g, b, endAlpha, light, true);
    }

    private static void beamFace(PoseStack pose, VertexConsumer c, float x0, float y0, float x1, float y1,
                                 float length, int r, int g, int b, int endAlpha, int light, boolean reverse) {
        if (!reverse) {
            beamVertex(pose, c, x0, y0, 0.0F, 0.0F, 0.0F, r, g, b, 255, light);
            beamVertex(pose, c, x0, y1, 0.0F, 0.0F, 1.0F, r, g, b, 255, light);
            beamVertex(pose, c, x1, y1, -length, 1.0F, 1.0F, r, g, b, endAlpha, light);
            beamVertex(pose, c, x1, y0, -length, 1.0F, 0.0F, r, g, b, endAlpha, light);
        } else {
            beamVertex(pose, c, x1, y0, -length, 1.0F, 0.0F, r, g, b, endAlpha, light);
            beamVertex(pose, c, x1, y1, -length, 1.0F, 1.0F, r, g, b, endAlpha, light);
            beamVertex(pose, c, x0, y1, 0.0F, 0.0F, 1.0F, r, g, b, 255, light);
            beamVertex(pose, c, x0, y0, 0.0F, 0.0F, 0.0F, r, g, b, 255, light);
        }
    }

    private static void beamVertex(PoseStack pose, VertexConsumer c, float x, float y, float z,
                                   float u, float v, int r, int g, int b, int a, int light) {
        c.addVertex(pose.last(), x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0.0F, 0.0F, 1.0F);
    }
}