package com.tacz.guns.crafting;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonElement;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 工作台配方的产物。
 *
 * <p>{@code id} 是枪包 id（{@code tacz:ak47}），不是物品注册名 —— 所有枪共用一个物品
 * {@code modern_kinetic_gun}，具体是哪把枪由数据组件决定，所以要用对应的 Builder 造栈。
 * {@code custom}/{@code item}/{@code block} 类型直接产出原版物品，{@code components} 是 26.4
 * 的数据组件补丁（例如画作配方的画作变体与自定义名称）。</p>
 */
public record TableResult(String type, Identifier id, int count, Identifier group, DataComponentPatch components) {
    public static final DataComponentPatch NO_COMPONENTS = DataComponentPatch.EMPTY;

    public TableResult(String type, Identifier id, int count, Identifier group) {
        this(type, id, count, group, NO_COMPONENTS);
    }

    public ItemStack createStack() {
        int amount = Math.max(1, count);
        return switch (type) {
            case "gun" -> GunItemBuilder.create().setId(id).setCount(amount).build();
            case "ammo" -> AmmoItemBuilder.create().setId(id).setCount(amount).build();
            case "attachment" -> AttachmentItemBuilder.create().setId(id).setCount(amount).build();
            case "custom", "item", "block" -> {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                if (item == null || item == net.minecraft.world.item.Items.AIR) {
                    GunMod.LOGGER.warn("[TACZ] 工作台配方产物物品不存在: {}", id);
                    yield ItemStack.EMPTY;
                }
                ItemStack stack = new ItemStack(item, amount);
                if (components != null && !components.isEmpty()) {
                    stack.applyComponents(components);
                }
                yield stack;
            }
            default -> ItemStack.EMPTY;
        };
    }

    /** 把 JSON 的 {@code components} 字段解析为 26.4 数据组件补丁。 */
    public static DataComponentPatch parseComponents(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return NO_COMPONENTS;
        }
        var result = DataComponentPatch.CODEC.parse(JsonOps.INSTANCE, element);
        if (result.result().isPresent()) {
            return result.result().get();
        }
        // 客户端在资源重载时还没有世界动态注册表（painting_variant 等），整包解析会整体失败，
        // 连 custom_name 都会丢。这里剔除依赖动态注册表的键后重试，其余组件（名称等）仍然保留。
        if (element.isJsonObject()) {
            var copy = element.getAsJsonObject().deepCopy();
            copy.remove("minecraft:painting/variant");
            var retry = DataComponentPatch.CODEC.parse(JsonOps.INSTANCE, copy);
            if (retry.result().isPresent()) {
                GunMod.LOGGER.debug("[TACZ] 工作台配方 components 的 painting/variant 将在服务端配方中解析，客户端暂略: {}",
                        result.error().map(e -> e.message()).orElse("unknown"));
                return retry.result().get();
            }
        }
        GunMod.LOGGER.warn("[TACZ] 工作台配方 components 解析失败: {}",
                result.error().map(e -> e.message()).orElse("unknown"));
        return NO_COMPONENTS;
    }
}
