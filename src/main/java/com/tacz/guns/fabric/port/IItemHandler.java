package com.tacz.guns.fabric.port;

import net.minecraft.world.item.ItemStack;

/**
 * Forge {@code net.minecraftforge.items.IItemHandler} 的最小替身。
 *
 * <p>26.4 的物品容器走原版 {@code Container} / Fabric 的 {@code ItemStorage}。
 * TACZ 的弹药箱、枪架等用这个接口做“按类型聚合”的非标准库存，这里保留同名同义的方法，
 * 内部仍然是一份 {@code AmmoStorageInventory}，只是不再通过 Capability 暴露。</p>
 */
public interface IItemHandler {
    int getSlots();

    ItemStack getStackInSlot(int slot);

    ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    ItemStack extractItem(int slot, int amount, boolean simulate);

    int getSlotLimit(int slot);

    boolean isItemValid(int slot, ItemStack stack);
}
