package com.tacz.guns.fabric.registry;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * 26.4 的物品属性工厂，理由与 {@link BlockProps} 相同：
 * {@link Item.Properties} 必须在 {@code new Item(...)} 之前就知道自己的 id。
 */
public final class ItemProps {
    private static final ThreadLocal<ResourceKey<Item>> CURRENT = new ThreadLocal<>();

    private ItemProps() {
    }

    static void begin(ResourceKey<Item> key) {
        CURRENT.set(key);
    }

    static void end() {
        CURRENT.remove();
    }

    public static Item.Properties of() {
        Item.Properties properties = new Item.Properties();
        ResourceKey<Item> key = CURRENT.get();
        if (key != null) {
            properties.setId(key);
        }
        return properties;
    }
}
