package com.tacz.guns.crafting;

import com.tacz.guns.fabric.port.DyeableLeatherItem;
import com.tacz.guns.init.ModRecipes;
import com.tacz.guns.item.GunPegboardItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 枪械挂板染色：合成格里放一个（未染色的）枪械挂板 + 任意数量的染料，按原版皮革染色公式混色。
 * 颜色写回 {@link DyeableLeatherItem} 的 {@code CustomColor} 数据，与挂板方块/物品渲染读取的字段一致。
 */
public class GunPegboardDyeRecipe extends CustomRecipe {
    public static final GunPegboardDyeRecipe INSTANCE = new GunPegboardDyeRecipe();

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean pegboard = false;
        boolean dye = false;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof GunPegboardItem) {
                if (pegboard) {
                    return false;
                }
                pegboard = true;
            } else if (stack.getItem() instanceof DyeItem) {
                dye = true;
            } else {
                return false;
            }
        }
        return pegboard && dye;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack pegboard = ItemStack.EMPTY;
        List<DyeColor> dyes = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof GunPegboardItem && pegboard.isEmpty()) {
                pegboard = stack.copyWithCount(1);
            } else if (stack.getItem() instanceof DyeItem) {
                DyeColor color = dyeColor(stack);
                if (color != null) {
                    dyes.add(color);
                }
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (pegboard.isEmpty() || dyes.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (pegboard.getItem() instanceof DyeableLeatherItem dyeable) {
            // 借用原版染皮革的混色实现：把当前颜色灌进临时皮革栈的 DYED_COLOR 组件，混完再读回。
            ItemStack scratch = new ItemStack(Items.LEATHER_CHESTPLATE);
            int current = dyeable.hasCustomColor(pegboard) ? dyeable.getColor(pegboard) : -1;
            if (current >= 0) {
                scratch.set(DataComponents.DYED_COLOR, new DyedItemColor(current));
            }
            DyedItemColor mixed = DyedItemColor.applyDyes(scratch, dyes).get(DataComponents.DYED_COLOR);
            if (mixed != null) {
                dyeable.setColor(pegboard, mixed.rgb());
            }
        }
        return pegboard;
    }

    private static DyeColor dyeColor(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        String path = id.getPath();
        if (path.endsWith("_dye")) {
            return DyeColor.byName(path.substring(0, path.length() - 4), null);
        }
        return null;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.GUN_PEGBOARD_DYE_SERIALIZER;
    }
}
