package com.tacz.guns.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.block.GunDisplayCaseBlock;
import com.tacz.guns.block.entity.GunDisplayCaseBlockEntity;
import com.tacz.guns.client.render.WorldItemSubmitter;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * 展示柜的 4x4 格枪械展示渲染（对应上游 {@code GunDisplayCaseRenderer}）。
 */
public class GunDisplayCaseRenderer implements BlockEntityRenderer<GunDisplayCaseBlockEntity, GunDisplayCaseRenderer.State> {
    private static final double ITEM_OFFSET = 0.4375D - 3.0D / 16.0D;
    private static final int DISPLAY_LIGHT = 0xF000F0;

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GunDisplayCaseBlockEntity blockEntity, State state, float partialTick,
                                   Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(GunDisplayCaseBlock.FACING);
        for (int i = 0; i < GunDisplayCaseBlockEntity.SLOT_COUNT; i++) {
            state.items[i] = blockEntity.getItem(i);
            state.rotations[i] = blockEntity.getRotation(i);
        }
        state.level = blockEntity.getLevel();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Level level = state.level;
        if (level == null) {
            return;
        }
        for (int slot = 0; slot < GunDisplayCaseBlockEntity.SLOT_COUNT; slot++) {
            ItemStack stack = state.items[slot];
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int row = slot / GunDisplayCaseBlockEntity.GRID_SIZE;
            int col = slot % GunDisplayCaseBlockEntity.GRID_SIZE;
            double x = (col + 0.5D) / GunDisplayCaseBlockEntity.GRID_SIZE - 0.5D;
            double y = (row + 0.5D) / GunDisplayCaseBlockEntity.GRID_SIZE - 0.5D;

            poseStack.pushPose();
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(180.0F - state.facing.get2DDataValue() * 90.0F)));
            poseStack.translate(x, y, ITEM_OFFSET);
            poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(state.rotations[slot] * 45.0F)));
            poseStack.scale(0.5F, 0.5F, 0.5F);
            WorldItemSubmitter.submit(poseStack, collector, stack, ItemDisplayContext.FIXED, level,
                    DISPLAY_LIGHT, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public final ItemStack[] items = new ItemStack[GunDisplayCaseBlockEntity.SLOT_COUNT];
        public final int[] rotations = new int[GunDisplayCaseBlockEntity.SLOT_COUNT];
        public Level level;
    }
}