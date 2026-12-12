package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * 26.4 的物品自定义渲染入口。
 *
 * <p>1.20.1 走 {@code BlockEntityWithoutLevelRenderer}（在 26.4 已被删除），
 * 现在改成 {@link SpecialModelRenderer}：物品模型在 {@code ItemStackRenderState} 上挂一层
 * {@code setupSpecialModel(renderer, 参数)}，绘制时由渲染器回调 {@link #submit}。</p>
 *
 * <p>参数是 bedrock 模型 id，绘制时按 id 从 {@link BedrockModelResourceSet} 取已烘焙的模型。</p>
 */
public class BedrockSpecialRenderer implements SpecialModelRenderer<Identifier> {
    private final Identifier defaultModel;

    public BedrockSpecialRenderer(Identifier defaultModel) {
        this.defaultModel = defaultModel;
    }

    @Override
    public void submit(Identifier modelId, PoseStack poseStack, SubmitNodeCollector collector,
                       int light, int overlay, boolean foil, int outlineColor) {
        Identifier id = modelId == null ? defaultModel : modelId;
        BedrockModel model = BedrockModelResourceSet.getInstance().getModel(id);
        if (model == null) {
            return;
        }
        RenderType renderType = RenderTypes.entityCutout(textureOf(id));
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light, overlay));
    }

    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        // 26.4 的包围盒用于 GUI 超大物品缩放，缺省不做特殊处理。
    }

    @Override
    public Identifier extractArgument(ItemStack stack) {
        return BedrockModelIds.of(stack, defaultModel);
    }

    /** 模型 id 对应的贴图：{@code <ns>:textures/entity/<path>.png}，与上游 bedrock 模型资源放一起。 */
    public static Identifier textureOf(Identifier modelId) {
        return Identifier.fromNamespaceAndPath(modelId.getNamespace(), "textures/entity/" + modelId.getPath() + ".png");
    }
}
