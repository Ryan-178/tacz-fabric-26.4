package com.tacz.guns.client.render;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;

/**
 * 26.4 的物品模型定义：{@code assets/<ns>/items/<item>.json} 里写
 * <pre>{@code {"model": {"type": "tacz:bedrock", "model": "tacz:some_model"}}}</pre>
 *
 * <p>1.20.1 的物品靠 {@code "parent": "builtin/entity"} 触发
 * {@code BlockEntityWithoutLevelRenderer}，这条路在 26.4 已经没有了，
 * 自定义几何必须走 {@link ItemModel} 编码器。</p>
 */
public record BedrockItemModelUnbaked(Identifier model) implements ItemModel.Unbaked {
    public static final MapCodec<BedrockItemModelUnbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("model").forGetter(BedrockItemModelUnbaked::model)
    ).apply(instance, BedrockItemModelUnbaked::new));

    @Override
    public MapCodec<? extends ItemModel.Unbaked> type() {
        return CODEC;
    }

    @Override
    public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
        return new BedrockItemModel(model);
    }

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
        // bedrock 模型由自己的资源集加载，不依赖原版模型解析器。
    }
}
