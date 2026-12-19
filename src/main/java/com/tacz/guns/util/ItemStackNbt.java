package com.tacz.guns.util;

import com.mojang.serialization.DataResult;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 26.4 移除了 {@code ItemStack#of(CompoundTag)} 与 {@code ItemStack#save(CompoundTag)}，
 * 统一走 {@link ItemStack#CODEC}。
 *
 * <p>解析失败时返回 {@link ItemStack#EMPTY}，避免因为个别损坏的 NBT 让整条读取链路抛异常。</p>
 */
public final class ItemStackNbt {
    private static final Logger LOGGER = LoggerFactory.getLogger("tacz/ItemStackNbt");

    private ItemStackNbt() {
    }

    public static ItemStack load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack parsed = ItemStack.CODEC.parse(NbtOps.INSTANCE, tag)
                .resultOrPartial(err -> LOGGER.debug("[TACZ] ItemStack NBT 解码失败: {}", err))
                .orElse(ItemStack.EMPTY);
        if (!parsed.isEmpty()) {
            return parsed;
        }
        return loadManually(tag);
    }

    /**
     * 手工兜底：按 {@code id / count / components} 三个字段自己拼一个 ItemStack。
     *
     * <p>{@link ItemStack#CODEC} 对「内嵌在别的数据里的物品快照」偶尔会挑字段（历史版本里
     * {@code tag} 与 {@code components} 两种写法并存）。配件就是这么存的：枪的
     * {@code tacz:gun_data} 里塞着配件的完整快照。一旦这里解码失败，表现是「装了配件但枪上什么都没有」，
     * 而且不报错——所以必须有一条不依赖 codec 的通路。</p>
     */
    private static ItemStack loadManually(CompoundTag tag) {
        Identifier id = Identifier.tryParse(tag.getStringOr("id", ""));
        if (id == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, Math.max(1, tag.getIntOr("count", 1)));
        tag.getCompound("components").ifPresent(components -> {
            DataComponentPatch patch = DataComponentPatch.CODEC.parse(NbtOps.INSTANCE, components)
                    .result().orElse(DataComponentPatch.EMPTY);
            stack.applyComponents(patch);
        });
        return stack;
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
