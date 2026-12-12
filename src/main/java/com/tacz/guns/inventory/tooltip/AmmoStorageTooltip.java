package com.tacz.guns.inventory.tooltip;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 移植占位：弹药箱 tooltip 的合并条目，M6 接入渲染时再补绘制。 */
public record AmmoStorageTooltip(List<Entry> entries) implements TooltipComponent {
    public record Entry(ItemStack stack, long count) {
    }
}
