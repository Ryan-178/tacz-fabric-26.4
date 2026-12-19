package com.tacz.guns.client.render.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.block.entity.GunPegboardBlockEntity;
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
 * 枪械挂板（双面，共 2×16 格）的展示渲染（对应上游 {@code GunPegboardRenderer}）。
 */
public class GunPegboardRenderer implements BlockEntityRenderer<GunPegboardBlockEntity, GunPegboardRenderer.State> {
    private static final double ITEM_FRAME_ITEM_OFFSET = 0.4375D - 3.0D / 16.0D;
    private static final int DISPLAY_LIGHT = 0xF000F0;

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GunPegboardBlockEntity blockEntity, State state, float partialTick,
                                   Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.glowing = blockEntity.isDisplayGlowing();
        for (int i = 0; i < GunPegboardBlockEntity.SLOT_COUNT; i++) {
            state.items[i] = blockEntity.getItem(i);
            state.rotations[i] = blockEntity.getRotation(i);
            state.slotFacings[i] = blockEntity.getSlotFacing(i);
        }
        state.level = blockEntity.getLevel();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Level level = state.level;
        if (level == null) {
            return;
        }
        int light = DISPLAY_LIGHT;
        for (int slot = 0; slot < GunPegboardBlockEntity.SLOT_COUNT; slot++) {
            ItemStack stack = state.items[slot];
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            Direction facing = state.slotFacings[slot];
            if (facing == null) {
                continue;
            }
            int row = (slot % GunPegboardBlockEntity.SLOTS_PER_FACE) / GunPegboardBlockEntity.GRID_SIZE;
            int col = slot % GunPegboardBlockEntity.GRID_SIZE;
            double x = (col + 0.5D) / GunPegboardBlockEntity.GRID_SIZE - 0.5D;
            double y = (row + 0.5D) / GunPegboardBlockEntity.GRID_SIZE - 0.5D;

            poseStack.pushPose();
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.rotate(new Quaternionf().rotationY((float) Math.toRadians(180.0F - facing.get2DDataValue() * 90.0F)));
            poseStack.translate(x, y, ITEM_FRAME_ITEM_OFFSET);
            poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(state.rotations[slot] * 45.0F)));
            poseStack.scale(0.5F, 0.5F, 0.5F);
            WorldItemSubmitter.submit(poseStack, collector, stack, ItemDisplayContext.FIXED, level,
                    light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    public static class State extends BlockEntityRenderState {
        public boolean glowing;
        public final ItemStack[] items = new ItemStack[GunPegboardBlockEntity.SLOT_COUNT];
        public final int[] rotations = new int[GunPegboardBlockEntity.SLOT_COUNT];
        public final Direction[] slotFacings = new Direction[GunPegboardBlockEntity.SLOT_COUNT];
        public Level level;
    }
}