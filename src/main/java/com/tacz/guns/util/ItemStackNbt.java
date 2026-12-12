package com.tacz.guns.util;

import com.mojang.serialization.DataResult;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * 26.4 移除了 {@code ItemStack#of(CompoundTag)} 与 {@code ItemStack#save(CompoundTag)}，
 * 统一走 {@link ItemStack#CODEC}。
 *
 * <p>解析失败时返回 {@link ItemStack#EMPTY}，避免因为个别损坏的 NBT 让整条读取链路抛异常。</p>
 */
public final class ItemStackNbt {
    private ItemStackNbt() {
    }

    public static ItemStack load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return ItemStack.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(ItemStack.EMPTY);
    }

    public static CompoundTag save(ItemStack stack) {
        CompoundTag out = new CompoundTag();
        write(stack, out);
        return out;
    }

    public static void write(ItemStack stack, CompoundTag target) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        DataResult<Tag> encoded = ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack);
        encoded.result().ifPresent(tag -> {
            if (tag instanceof CompoundTag compoundTag) {
                target.merge(compoundTag);
            }
        });
    }
}
