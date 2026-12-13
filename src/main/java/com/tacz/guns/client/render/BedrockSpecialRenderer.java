package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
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
        com.tacz.guns.client.model.AnimatedBedrockModel animated = com.tacz.guns.client.model.AnimatedModelCache.get(id);
        if (animated == null) {
            return;
        }
        BedrockModel model = animated.getModel();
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

    /**
     * 模型 id 对应的贴图。
     *
     * <p>bedrock 模型文件本身不带贴图路径，1.20.1 是在渲染器里写死的。迁移后统一按约定找：
     * 先找 {@code textures/block/<path>.png}（工作台、雕像、靶子这类方块模型），
     * 再找 {@code textures/entity/<path>.png}（弹药、弹道这类实体模型），
     * 都没有就退回 {@code textures/entity/empty.png}——宁可画成透明，也不要让整块变成紫黑格。</p>
     */
    public static Identifier textureOf(Identifier modelId) {
        // 枪包的约定：模型 geo_models/<dir>/<name>[_geo].json，贴图 textures/<dir>/uv/<name>.png。
        // 例如 block/gun_smith_table -> textures/block/uv/gun_smith_table.png，
        // gun/ak47_geo -> textures/gun/uv/ak47.png。不在这里探测文件是否存在——每帧一次 I/O
        // 不值得，缺图时紫黑格比卡顿更好定位。
        String path = modelId.getPath();
        int slash = path.indexOf('/');
        String dir = slash > 0 ? path.substring(0, slash) : path;
        String name = slash > 0 ? path.substring(slash + 1) : path;
        int slash2 = name.lastIndexOf('/');
        if (slash2 >= 0) {
            name = name.substring(slash2 + 1);
        }
        if (name.endsWith("_geo")) {
            name = name.substring(0, name.length() - 4);
        }
        return Identifier.fromNamespaceAndPath(modelId.getNamespace(), "textures/" + dir + "/uv/" + name + ".png");
    }
}
