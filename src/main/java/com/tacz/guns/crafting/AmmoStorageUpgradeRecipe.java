package com.tacz.guns.crafting;

import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.init.ModRecipes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * 弹药储存升级：3x3 工作格里，中心放弹药储存方块，其余 8 格放金锭（铁→金）或钻石（金→钻石）。
 * 铁质储存 + 8 金锭 → 金质储存；金质储存 + 8 钻石 → 钻石储存。
 * 升级保留方块实体里的弹药库存（{@code minecraft:block_entity_data} 组件随之复制）。
 */
public class AmmoStorageUpgradeRecipe extends CustomRecipe {
    public static final AmmoStorageUpgradeRecipe INSTANCE = new AmmoStorageUpgradeRecipe();

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) {
            return false;
        }
        ItemStack center = input.getItem(1, 1);
        boolean ironToGold = center.is(ModBlocks.AMMO_STORAGE.get().asItem());
        boolean goldToDiamond = center.is(ModBlocks.AMMO_STORAGE_GOLD.get().asItem());
        if (!ironToGold && !goldToDiamond) {
            return false;
        }
        ItemStack materialExpected = ironToGold ? new ItemStack(Items.GOLD_INGOT) : new ItemStack(Items.DIAMOND);
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                if (x == 1 && y == 1) {
                    continue;
                }
                ItemStack stack = input.getItem(x, y);
                if (stack.isEmpty() || !stack.is(materialExpected.getItem())) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack center = input.getItem(1, 1);
        boolean ironToGold = center.is(ModBlocks.AMMO_STORAGE.get().asItem());
        boolean goldToDiamond = center.is(ModBlocks.AMMO_STORAGE_GOLD.get().asItem());
        if (!ironToGold && !goldToDiamond) {
            return ItemStack.EMPTY;
        }
        ItemStack result = new ItemStack(
                (ironToGold ? ModBlocks.AMMO_STORAGE_GOLD : ModBlocks.AMMO_STORAGE_DIAMOND).get().asItem());
        TypedEntityData<BlockEntityType<?>> data = center.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data != null) {
            result.set(DataComponents.BLOCK_ENTITY_DATA, data);
        }
        return result;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.AMMO_STORAGE_UPGRADE_SERIALIZER;
    }
}
