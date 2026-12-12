package com.tacz.guns.inventory.tooltip;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 弹药箱物品提示图占位，M5 补客户端绘制。 */
public final class AmmoStorageTooltip implements TooltipComponent {
    private final List<Entry> entries;
    private final int hiddenCount;

    public AmmoStorageTooltip(List<Entry> entries, int hiddenCount) {
        this.entries = entries;
        this.hiddenCount = hiddenCount;
    }

    public List<Entry> entries() {
        return entries;
    }

    public int hiddenCount() {
        return hiddenCount;
    }

    public record Entry(ItemStack ammo, long count) {
    }
}
