package com.tacz.guns.crafting;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 工作台配方。
 *
 * <p>不实现原版 {@code Recipe}：工作台不是原版的 3x3 合成，材料也不进容器格子
 * （直接从背包扣），套用 {@code RecipeManager} 反而要绕一圈。这里维护一份自己的表，
 * 由 {@link GunSmithTableRecipeManager} 在资源重载时从枪包的 {@code data/tacz/recipes} 读取。</p>
 */
public record GunSmithTableRecipe(Identifier id, List<TableMaterial> materials, TableResult result) {
    /** 配方所属分类，对应界面左侧的标签页。 */
    public Identifier getTab() {
        return result.group();
    }

    public ItemStack getOutput() {
        return result.createStack();
    }
}
