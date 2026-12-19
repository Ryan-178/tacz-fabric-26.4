package com.tacz.guns.client.render.block;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.block.TargetBlock;
import com.tacz.guns.block.entity.TargetBlockEntity;
import com.tacz.guns.client.render.BedrockRender;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 人形靶渲染（对应上游 {@code TargetRenderer}）：靶身随命中角度上下摆动，有主人时画玩家皮肤头。
 */
public class TargetRenderer implements BlockEntityRenderer<TargetBlockEntity, TargetRenderer.State> {
    public static final Identifier MODEL_ID = Identifier.fromNamespaceAndPath("tacz", "block/target");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("tacz", "textures/block/target.png");

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TargetBlockEntity blockEntity, State state, float partialTick,
                                   Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(TargetBlock.FACING);
        state.deg = -Mth.lerp(partialTick, blockEntity.oRot, blockEntity.rot);
        state.owner = blockEntity.getOwner();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(MODEL_ID);
        if (model == null) {
            return;
        }
        BedrockBone upper = model.getBoneMap().get("target_upper");
        BedrockBone head = model.getBoneMap().get("head");
        float rad = (float) Math.toRadians(state.deg);
        if (upper != null) {
            upper.rotation = new Quaternionf().rotationX(rad);
        }
        if (head != null) {
            head.visible = false;
        }

        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.225D, 0.5D);
        poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(-state.facing.get2DDataValue() * 90.0F)));
        poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(180.0F)));
        poseStack.translate(0.0D, -1.275D, 0.0125D);

        RenderType renderType = RenderTypes.entityTranslucent(TEXTURE);
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY));

        if (state.owner != null && head != null) {
            poseStack.translate(0.0D, 1.25D, 0.0D);
            poseStack.rotate(new Quaternionf().rotationX(rad));
            Identifier skin = DefaultPlayerSkin.get(state.owner).body().texturePath();
            RenderType skullType = RenderTypes.entityCutout(skin);
            BedrockRender.submit(collector, poseStack, skullType,
                    (pose, consumer) -> renderBone(head, pose, consumer, light));
        }
        poseStack.popPose();
    }

    private static void renderBone(BedrockBone bone, PoseStack pose, VertexConsumer consumer, int light) {
        bone.visible = true;
        bone.render(pose, consumer, light, OverlayTexture.NO_OVERLAY);
        bone.visible = false;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public float deg;
        public GameProfile owner;
    }
}