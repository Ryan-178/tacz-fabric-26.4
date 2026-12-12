package com.tacz.guns.inventory.tooltip;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** 移植占位：1.20.1 的枪械 tooltip 图像组件，M6 接入渲染时再补实现。 */
public record GunTooltip(ItemStack stack, Object gun, net.minecraft.resources.Identifier ammoId, Object index) implements TooltipComponent {
}
