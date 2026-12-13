package com.tacz.guns.compat.jei;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.crafting.GunSmithTableRecipeManager;
import com.tacz.guns.init.ModBlocks;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.Identifier;

/**
 * JEI 插件：把工作台配方接到 JEI 的配方列表里。
 *
 * <p>工作台配方不走原版 {@code RecipeManager}（材料不进格子、直接从背包扣），
 * 所以 JEI 默认看不到；这里用 {@link GunSmithTableRecipeManager} 的自建表注册一个独立分类。</p>
 *
 * <p>依赖是 {@code compileOnly}：不装 JEI 时这个类不会被加载，模组照常工作。</p>
 */
@JeiPlugin
public class TaczJeiPlugin implements IModPlugin {
    public static final IRecipeType<GunSmithTableRecipe> GUN_SMITH_TABLE =
            IRecipeType.create(Identifier.fromNamespaceAndPath("tacz", "gun_smith_table"), GunSmithTableRecipe.class);

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("tacz", "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new GunSmithTableJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var all = GunSmithTableRecipeManager.getAll();
        if (!all.isEmpty()) {
            registration.addRecipes(GUN_SMITH_TABLE, all);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModBlocks.GUN_SMITH_TABLE.get(), GUN_SMITH_TABLE);
    }
}
