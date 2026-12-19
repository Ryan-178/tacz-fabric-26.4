package com.tacz.guns.client.render.entity;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.render.BedrockRender;
import com.tacz.guns.entity.TargetMinecart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/**
 * 靶车渲染（对应上游 {@code TargetMinecartRenderer}）：自绘整个靶车基岩模型（包含矿车底座），
 * 有主人时在靶头位置贴玩家皮肤。
 */
public class TargetMinecartRenderer extends EntityRenderer<TargetMinecart, TargetMinecartRenderer.State> {
    public static final Identifier MODEL_ID = Identifier.fromNamespaceAndPath("tacz", "block/target_minecart");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("tacz", "textures/entity/target_minecart.png");

    public TargetMinecartRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TargetMinecart entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot(partialTick);
        state.xRot = entity.getXRot(partialTick);
        state.owner = entity.getGameProfile();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(MODEL_ID);
        if (model == null) {
            return;
        }
        BedrockBone head = model.getBoneMap().get("head");
        BedrockBone head2 = model.getBoneMap().get("head2");
        if (head != null) {
            head.visible = false;
        }
        if (head2 != null) {
            head2.visible = false;
        }

        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(state.yRot)));
        poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(-state.xRot)));
        poseStack.translate(0.0D, 0.375D, 0.0D);
        poseStack.scale(0.9F, 0.9F, 0.9F);
        poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(-90.0F)));

        RenderType renderType = RenderTypes.entityTranslucent(TEXTURE);
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY));

        if (state.owner != null && head != null && head2 != null) {
            poseStack.translate(0.0D, 1.0D, -4.5D / 16.0D);
            Identifier skin = DefaultPlayerSkin.get(state.owner).body().texturePath();
            RenderType skinType = RenderTypes.entityTranslucentCull(skin);
            BedrockRender.submit(collector, poseStack, skinType,
                    (pose, consumer) -> renderOwnerBone(head, pose, consumer, light));
            poseStack.translate(0.0D, 0.0D, 0.01D);
            BedrockRender.submit(collector, poseStack, skinType,
                    (pose, consumer) -> renderOwnerBone(head2, pose, consumer, light));
        }
        poseStack.popPose();
    }

    private static void renderOwnerBone(BedrockBone bone, PoseStack pose, VertexConsumer consumer, int light) {
        bone.visible = true;
        bone.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        bone.visible = false;
    }

    public static class State extends EntityRenderState {
        public float yRot;
        public float xRot;
        public GameProfile owner;
    }
}