package com.tacz.guns.compat.jei;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.crafting.TableMaterial;
import com.tacz.guns.init.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 工作台在 JEI 里的分类页。
 *
 * <p>版式：左边一列材料（每格显示物品图标与所需数量），中间一个箭头，右边产物。
 * 材料是标签（{@code #forge:ingots/iron}）时用一个「通用标签」占位物品显示，
 * 并把标签名写进 tooltip——JEI 没有「标签本身」这种 ingredient。</p>
 */
public class GunSmithTableJeiCategory implements IRecipeCategory<GunSmithTableRecipe> {
    private static final int COLUMNS = 3;
    private static final int SLOT = 18;
    private static final int PADDING = 4;

    private final IDrawable background;
    private final IDrawable icon;

    public GunSmithTableJeiCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemStack(new ItemStack(ModBlocks.GUN_SMITH_TABLE.get()));
        this.background = null;
    }

    @Override
    public IRecipeType<GunSmithTableRecipe> getRecipeType() {
        return TaczJeiPlugin.GUN_SMITH_TABLE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.tacz.gun_smith_table.title");
    }

    @Override
    public int getWidth() {
        return COLUMNS * SLOT + 60;
    }

    @Override
    public int getHeight() {
        return 3 * SLOT + PADDING * 2;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, GunSmithTableRecipe recipe, IFocusGroup focuses) {
        List<TableMaterial> materials = recipe.materials();
        for (int i = 0; i < materials.size(); i++) {
            TableMaterial material = materials.get(i);
            int x = PADDING + (i % COLUMNS) * SLOT;
            int y = PADDING + (i / COLUMNS) * SLOT;
            var slot = builder.addInputSlot(x, y).setStandardSlotBackground();
            if (material.getItem() != null) {
                slot.addItemStack(new ItemStack(material.getItem(), material.getCount()));
            } else if (material.getTag() != null) {
                // 标签：把标签下所有物品都塞进同一格，JEI 会自动做轮播。
                var stacks = new ArrayList<ItemStack>();
                // 26.4 的 Registry 只能按 Stream 遍历标签，换成 filter + findFirst。
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags()
                        .filter(named -> named.key().equals(material.getTag()))
                        .findFirst()
                        .ifPresent(named -> named.forEach(holder ->
                                stacks.add(new ItemStack(holder.value(), material.getCount()))));
                if (stacks.isEmpty()) {
                    // 标签在当前环境没有对应物品时，至少显示成空槽，避免布局错位。
                    slot.addItemStack(ItemStack.EMPTY);
                } else {
                    slot.addItemStacks(stacks);
                }
            }
        }
        builder.addOutputSlot(getWidth() - SLOT - PADDING, PADDING)
                .setOutputSlotBackground()
                .addItemStack(recipe.getOutput());
    }

    @Override
    public void draw(GunSmithTableRecipe recipe, IRecipeSlotsView slotsView, GuiGraphicsExtractor graphics,
                     double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        List<TableMaterial> materials = recipe.materials();
        for (int i = 0; i < materials.size(); i++) {
            int x = PADDING + (i % COLUMNS) * SLOT;
            int y = PADDING + (i / COLUMNS) * SLOT;
            String count = "x" + materials.get(i).getCount();
            graphics.text(font, count, x + 10, y + 9, 0xFF808080, true);
        }
    }
}
