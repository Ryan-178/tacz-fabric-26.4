package com.tacz.guns.item;

import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.inventory.tooltip.AmmoStorageTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AmmoStorageBlockItem extends BlockItem {
    private static final int MAX_TOOLTIP_ITEMS = 5;
    private static final String ENTRIES_TAG = "Entries";
    private static final String STACK_TAG = "Stack";
    private static final String COUNT_TAG = "Count";

    public AmmoStorageBlockItem(Block block) {
        super(block, new Item.Properties().stacksTo(1));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        if (getBlock() == ModBlocks.AMMO_STORAGE_GOLD.get()) {
            return name.copy().withStyle(ChatFormatting.YELLOW);
        }
        if (getBlock() == ModBlocks.AMMO_STORAGE_DIAMOND.get()) {
            return name.copy().withStyle(ChatFormatting.AQUA);
        }
        return name;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltipOut, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipOut, flag);
        tooltipOut.accept(Component.translatable("tooltip.tacz.ammo_storage.description").withStyle(ChatFormatting.GRAY));
        tooltipOut.accept(Component.translatable("tooltip.tacz.ammo_storage.description.extra").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        CompoundTag blockEntityTag = BlockItem.getBlockEntityData(stack);
        if (blockEntityTag == null || !blockEntityTag.contains(ENTRIES_TAG)) {
            return Optional.empty();
        }
        ListTag entries = blockEntityTag.getList(ENTRIES_TAG, Tag.TAG_COMPOUND);
        List<AmmoStorageTooltip.Entry> mergedEntries = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entryTag = entries.getCompound(i).orElseGet(net.minecraft.nbt.CompoundTag::new);
            if (!entryTag.contains(STACK_TAG)) {
                continue;
            }
            ItemStack entryStack = com.tacz.guns.util.ItemStackNbt.load(entryTag.getCompound(STACK_TAG).orElseGet(net.minecraft.nbt.CompoundTag::new));
            long count = entryTag.getLongOr(COUNT_TAG, 0L);
            if (entryStack.isEmpty() || count <= 0) {
                continue;
            }
            mergeTooltipEntry(mergedEntries, entryStack, count);
        }
        if (mergedEntries.isEmpty()) {
            return Optional.empty();
        }
        int displayed = Math.min(MAX_TOOLTIP_ITEMS, mergedEntries.size());
        List<AmmoStorageTooltip.Entry> tooltipEntries = new ArrayList<>(mergedEntries.subList(0, displayed));
        return Optional.of(new AmmoStorageTooltip(tooltipEntries, mergedEntries.size() - displayed));
    }

    private static void mergeTooltipEntry(List<AmmoStorageTooltip.Entry> entries, ItemStack stack, long count) {
        for (int i = 0; i < entries.size(); i++) {
            AmmoStorageTooltip.Entry entry = entries.get(i);
            if (ItemStack.isSameItemSameComponents(entry.ammo(), stack)) {
                long mergedCount = saturatedAdd(entry.count(), count);
                entries.set(i, new AmmoStorageTooltip.Entry(entry.ammo(), mergedCount));
                return;
            }
        }
        ItemStack sample = stack.copy();
        sample.setCount(1);
        entries.add(new AmmoStorageTooltip.Entry(sample, count));
    }

    private static long saturatedAdd(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
