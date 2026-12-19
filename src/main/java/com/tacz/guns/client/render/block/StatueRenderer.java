package com.tacz.guns.client.render.block;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.block.StatueBlock;
import com.tacz.guns.block.entity.StatueBlockEntity;
import com.tacz.guns.client.render.BedrockRender;
import com.tacz.guns.client.render.WorldItemSubmitter;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 枪械雕像渲染（对应上游 {@code StatueRenderer}）。
 */
public class StatueRenderer implements BlockEntityRenderer<StatueBlockEntity, StatueRenderer.State> {
    public static final Identifier MODEL_ID = Identifier.fromNamespaceAndPath("tacz", "block/statue");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("tacz", "textures/block/statue.png");
    private static final int DISPLAY_LIGHT = 0xF000F0;

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StatueBlockEntity blockEntity, State state, float partialTick,
                                   Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(StatueBlock.FACING);
        state.gunItem = blockEntity.getGunItem();
        state.level = blockEntity.getLevel();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(MODEL_ID);
        if (model == null) {
            return;
        }
        Level level = state.level;
        poseStack.pushPose();
        Direction facing = state.facing;
        poseStack.translate(0.5D, 1.5D, 0.5D);
        poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(-((facing.get2DDataValue() + 2) % 4 * 90))));
        poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(180.0F)));

        RenderType renderType = RenderTypes.entityCutout(TEXTURE);
        int light = state.lightCoords;
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY));

        ItemStack stack = state.gunItem;
        if (level != null && stack != null && !stack.isEmpty()) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
            poseStack.translate(0.0D, -0.875D, -1.2D);
            poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(180.0F)));
            double offset = Math.sin(System.currentTimeMillis() / 500.0) * 0.1;
            poseStack.translate(0.0D, offset, 0.0D);
            WorldItemSubmitter.submit(poseStack, collector, stack, ItemDisplayContext.FIXED, level,
                    DISPLAY_LIGHT, OverlayTexture.NO_OVERLAY);
        }
        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public ItemStack gunItem = ItemStack.EMPTY;
        public Level level;
    }
}