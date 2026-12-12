package com.tacz.guns.fabric.port;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Forge 能力系统（{@code ForgeCapabilities.ITEM_HANDLER}）的 26.4 替身。
 *
 * <p>1.20.1 里枪械通过 {@code entity.getCapability(...)} 拿到一个可插入/抽取的物品容器，
 * 从而兼容背包扩展模组。26.4 取消了 Capability，这里只覆盖原版玩家的主背包，
 * 语义等价于“往玩家背包里塞弹药、从背包里扣子弹”。</p>
 */
public final class InventoryCapability {
    private InventoryCapability() {
    }

    public static LazyOptional<IItemHandler> itemHandler(LivingEntity entity) {
        if (entity instanceof Player player) {
            return LazyOptional.of(() -> new PlayerInventoryHandler(player));
        }
        return LazyOptional.empty();
    }

    /** 依次往各槽位塞入，返回塞不进去的剩余部分（对应 Forge 的 ItemHandlerHelper.insertItemStacked）。 */
    public static net.minecraft.world.item.ItemStack insertStacked(IItemHandler handler, net.minecraft.world.item.ItemStack stack) {
        net.minecraft.world.item.ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    /** 玩家主背包（27 格快捷栏 + 背包，不含护甲与副手）的 {@link IItemHandler} 视图。 */
    public static final class PlayerInventoryHandler implements IItemHandler {
        private final Player player;

        public PlayerInventoryHandler(Player player) {
            this.player = player;
        }

        @Override
        public int getSlots() {
            return 36;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return player.getInventory().getItem(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) {
                return stack;
            }
            ItemStack existing = player.getInventory().getItem(slot);
            int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
            if (!existing.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                    return stack;
                }
                limit -= existing.getCount();
            }
            if (limit <= 0) {
                return stack;
            }
            int moved = Math.min(limit, stack.getCount());
            if (!simulate) {
                if (existing.isEmpty()) {
                    player.getInventory().setItem(slot, stack.copyWithCount(moved));
                } else {
                    existing.grow(moved);
                }
                player.getInventory().setChanged();
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack existing = player.getInventory().getItem(slot);
            if (existing.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int taken = Math.min(amount, existing.getCount());
            ItemStack result = existing.copyWithCount(taken);
            if (!simulate) {
                existing.shrink(taken);
                if (existing.isEmpty()) {
                    player.getInventory().setItem(slot, ItemStack.EMPTY);
                }
                player.getInventory().setChanged();
            }
            return result;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }
    }
}
