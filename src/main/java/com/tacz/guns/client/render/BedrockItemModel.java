package com.tacz.guns.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 把物品渲染接到 {@link BedrockSpecialRenderer} 的 {@link ItemModel} 实现。
 *
 * <p>26.4 的物品渲染是「先抽状态、再统一提交」两段式：
 * {@code update(...)} 只负责往 {@link ItemStackRenderState} 里塞渲染层，
 * 真正的绘制发生在渲染线程的 {@code submit(...)}。</p>
 */
public class BedrockItemModel implements ItemModel {
    private final BedrockSpecialRenderer renderer;
    private final Identifier defaultModel;

    public BedrockItemModel(Identifier defaultModel) {
        this.defaultModel = defaultModel;
        this.renderer = new BedrockSpecialRenderer(defaultModel);
    }

    @Override
    public void update(ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver,
                       ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed) {
        // 第三参是 items/*.json 里声明的模型，它比「注册名同名模型」更权威：
        // modern_kinetic_gun 这个物品对应的是 ak47 的模型，两者名字本来就不一样。
        state.newLayer().setupSpecialModel(renderer, BedrockModelIds.of(stack, defaultModel, true));
    }
}
