package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 用 bedrock 模型渲染方块实体的通用渲染器。
 *
 * <p>26.4 把方块渲染拆成 {@code extractRenderState}（主线程抽数据）与
 * {@code submit}（渲染线程提交绘制）两段，并且渲染器带一个 RenderState 泛型参数。</p>
 */
public class BedrockBlockEntityRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, BedrockBlockEntityRenderer.State> {
    private final Identifier modelId;

    public BedrockBlockEntityRenderer(Identifier modelId) {
        this.modelId = modelId;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        com.tacz.guns.client.model.AnimatedBedrockModel animated = com.tacz.guns.client.model.AnimatedModelCache.get(modelId);
        if (animated == null) {
            return;
        }
        BedrockModel model = animated.getModel();
        RenderType renderType = RenderTypes.entityCutout(BedrockSpecialRenderer.textureOf(modelId));
        int light = state.lightCoords;
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY));
    }

    /** 只需要基类的光照与位置，额外数据由子类按需扩展。 */
    public static class State extends BlockEntityRenderState {
    }
}
