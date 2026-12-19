package com.tacz.guns.client.render;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 物品渲染参数：要么是一个 3D 基岩模型，要么是一张平面图标。
 *
 * <p>枪包里 130 个配件只有 102 个带 3D 模型，剩下 28 个（弹匣扩容、弹药类型改装）
 * 在原版里是靠 {@code textures/attachment/slot/<id>.png} 这张槽位图显示的。
 * 26.4 没有 {@code BlockEntityWithoutLevelRenderer}，只能把「画一张平面图」也做成
 * 自定义模型，否则这些配件在背包和创造栏里是全透明的。</p>
 *
 * <p>{@code stack} 只用于「枪上要跟着画的配件」「枪口火光」这类需要物品数据的场景，
 * 不参与图集的身份判重（身份只认渲染器 + 模型 + 平面图）。</p>
 *
 * <p>{@code owner} 是手持这把枪的实体（第三称渲染时由 {@code ItemModel.update} 的
 * {@code ItemOwner} 传进来）。枪口火光按实体记了开火时间戳，必须拿到射手才能查到。</p>
 */
public record ItemRenderArg(@Nullable Identifier model, @Nullable Identifier flatTexture, boolean gui,
                            @Nullable ItemStack stack, @Nullable ItemDisplayContext context,
                            @Nullable LivingEntity owner) {
    public ItemRenderArg(@Nullable Identifier model, @Nullable Identifier flatTexture) {
        this(model, flatTexture, false, null, null, null);
    }

    public ItemRenderArg(@Nullable Identifier model, @Nullable Identifier flatTexture, boolean gui) {
        this(model, flatTexture, gui, null, null, null);
    }

    public ItemRenderArg(@Nullable Identifier model, @Nullable Identifier flatTexture, boolean gui, @Nullable ItemStack stack) {
        this(model, flatTexture, gui, stack, null, null);
    }

    public ItemRenderArg withContext(@Nullable ItemDisplayContext context) {
        return new ItemRenderArg(model, flatTexture, gui, stack, context, owner);
    }

    public ItemRenderArg withGui(boolean gui) {
        return new ItemRenderArg(model, flatTexture, gui, stack, context, owner);
    }

    public ItemRenderArg withOwner(@Nullable LivingEntity owner) {
        return new ItemRenderArg(model, flatTexture, gui, stack, context, owner);
    }
}
