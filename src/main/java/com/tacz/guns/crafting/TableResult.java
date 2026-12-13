package com.tacz.guns.crafting;

import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 工作台配方的产物。
 *
 * <p>{@code id} 是枪包 id（{@code tacz:ak47}），不是物品注册名 —— 所有枪共用一个物品
 * {@code modern_kinetic_gun}，具体是哪把枪由数据组件决定，所以要用对应的 Builder 造栈。</p>
 */
public record TableResult(String type, Identifier id, int count, Identifier group) {
    public ItemStack createStack() {
        int amount = Math.max(1, count);
        return switch (type) {
            case "gun" -> GunItemBuilder.create().setId(id).setCount(amount).build();
            case "ammo" -> AmmoItemBuilder.create().setId(id).setCount(amount).build();
            case "attachment" -> AttachmentItemBuilder.create().setId(id).setCount(amount).build();
            default -> ItemStack.EMPTY;
        };
    }
}
