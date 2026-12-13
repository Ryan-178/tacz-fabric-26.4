package com.tacz.guns.crafting;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 工作台配方的一项材料。
 *
 * <p>枪包的写法有两种：直接给物品（{@code {"item": "tacz:xxx"}}），或者给标签
 * （{@code {"item": {"tag": "forge:ingots/copper"}}}）。这里两种都保留，
 * 匹配时按各自语义判断。</p>
 */
public final class TableMaterial {
    private final int count;
    @Nullable
    private final Item item;
    @Nullable
    private final TagKey<Item> tag;

    private TableMaterial(int count, @Nullable Item item, @Nullable TagKey<Item> tag) {
        this.count = Math.max(1, count);
        this.item = item;
        this.tag = tag;
    }

    public static TableMaterial ofItem(Item item, int count) {
        return new TableMaterial(count, item, null);
    }

    public static TableMaterial ofTag(TagKey<Item> tag, int count) {
        return new TableMaterial(count, null, tag);
    }

    public int getCount() {
        return count;
    }

    @Nullable
    public Item getItem() {
        return item;
    }

    @Nullable
    public TagKey<Item> getTag() {
        return tag;
    }

    public boolean test(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (tag != null) {
            return stack.is(tag);
        }
        return item != null && stack.is(item);
    }

    /** 用于界面上显示「这是什么东西」的名称。 */
    public String describe() {
        if (item != null) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            return id == null ? "?" : id.toString();
        }
        return tag == null ? "?" : "#" + tag.location();
    }
}
