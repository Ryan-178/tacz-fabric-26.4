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
        ItemRenderArg arg = BedrockModelIds.argOf(stack, defaultModel);
        arg = arg.withContext(context);
        // 第三称渲染时把「谁拿着这把枪」带上：枪口火光按实体记录了开火时间戳。
        arg = arg.withOwner(owner == null ? null : owner.asLivingEntity());
        if (context == ItemDisplayContext.GUI) {
            arg = arg.withGui(true);
        }
        // 26.4 的 GUI 物品图标不是每帧画模型，而是先画进 GuiItemAtlas 再复用。
        // 图集用 getModelIdentity() 判断「同不同一个图标」；不登记身份元素的话，
        // 所有 bedrock 物品的身份都是空列表，图集会把第一把枪的图标当成所有人的图标，
        // 表现就是创造栏里 70 把枪、47 个瞄具全是同一个模型。vanilla 的
        // SpecialModelWrapper 同样会 append argument，这里必须照做。
        state.appendModelIdentityElement(renderer);
        state.appendModelIdentityElement(arg == null ? "null" : arg.model());
        if (arg != null && arg.flatTexture() != null) {
            state.appendModelIdentityElement(arg.flatTexture());
        }
        state.newLayer().setupSpecialModel(renderer, arg);
    }
}
