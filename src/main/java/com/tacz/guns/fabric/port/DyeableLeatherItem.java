package com.tacz.guns.fabric.port;

import net.minecraft.world.item.ItemStack;

/**
 * Forge {@code DyeableLeatherItem} 的占位接口。
 *
 * <p>26.4 把“可染色”变成了 {@code DataComponents.DYED_COLOR} 组件，物品不再实现接口。
 * 这里保留接口，方法走 {@link StackData} 的组件读写，行为等价。</p>
 */
public interface DyeableLeatherItem {
    default boolean hasCustomColor(ItemStack stack) {
        return StackData.getTag(stack) != null && StackData.getTag(stack).contains("CustomColor");
    }

    default int getColor(ItemStack stack) {
        return StackData.getTag(stack) == null ? 0xA06540 : StackData.getTag(stack).getIntOr("CustomColor", 0xA06540);
    }

    default void setColor(ItemStack stack, int color) {
        StackData.getOrCreateTag(stack).putInt("CustomColor", color);
    }

    default void clearColor(ItemStack stack) {
        if (StackData.getTag(stack) != null) {
            StackData.getTag(stack).remove("CustomColor");
        }
    }
}
