package com.tacz.guns.inventory;

import com.tacz.guns.block.entity.AmmoStorageBlockEntity;
import com.tacz.guns.init.ModMenus;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 弹药箱菜单。
 *
 * <p>弹药箱的存储是「弹药类型 → 数量」的聚合表，不是普通格子，所以这里用一份只读镜像
 * 来显示（每个类型占一格、数量体现在物品栈数量上），取出通过界面按钮走
 * {@link #clickMenuButton}，避免把聚合表硬套成可读写的 {@code Container}。</p>
 */
public class AmmoStorageMenu extends AbstractContainerMenu {
    private static final int STORAGE_SLOTS = AmmoStorageBlockEntity.MAX_AMMO_TYPES;
    private static final int INVENTORY_START = STORAGE_SLOTS;

    /** 打开菜单时由方块实体临时写入（26.4 的 MenuType 构造拿不到方块坐标）。 */
    private static final ThreadLocal<AmmoStorageBlockEntity> PENDING = new ThreadLocal<>();

    private final SimpleContainer mirror = new SimpleContainer(STORAGE_SLOTS);
    private final AmmoStorageBlockEntity storage;
    private final Player owner;

    public static void open(AmmoStorageBlockEntity blockEntity) {
        PENDING.set(blockEntity);
    }

    public AmmoStorageMenu(int syncId, Inventory inventory) {
        super(ModMenus.AMMO_STORAGE.get(), syncId);
        this.owner = inventory.player;
        AmmoStorageBlockEntity pending = PENDING.get();
        PENDING.remove();
        this.storage = pending;
        if (storage != null) {
            int slot = 0;
            for (AmmoStorageInventory.Content content : storage.getContents()) {
                if (slot >= STORAGE_SLOTS) {
                    break;
                }
                if (content.count() > 0 && !content.sample().isEmpty()) {
                    mirror.setItem(slot, content.sample().copyWithCount((int) Math.min(content.count(), 99)));
                }
                slot++;
            }
        }
        // 上方 3x9 只读存储预览
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(mirror, col + row * 9, 8 + col * 18, 18 + row * 18, Slot.Section.CONTAINER) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                });
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 92 + row * 18, Slot.Section.INVENTORY));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 150, Slot.Section.HOTBAR));
        }
    }

    /** 把某一格对应的弹药全部取到背包。 */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (storage == null || id < 0 || id >= STORAGE_SLOTS) {
            return false;
        }
        var contents = storage.getContents();
        if (id >= contents.size()) {
            return false;
        }
        var content = contents.get(id);
        if (content.count() <= 0) {
            return false;
        }
        ItemStack taken = storage.extractAmmo(content.sample(), (int) Math.min(content.count(), Integer.MAX_VALUE), false);
        if (!taken.isEmpty() && !player.getInventory().add(taken)) {
            player.drop(taken, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /** 对某一类弹药的操作。 */
    public enum Action {
        /** 取一组（一个堆叠上限）。 */
        TAKE_ONE,
        /** 全取。 */
        TAKE_ALL
    }

    /** 服务端执行一次弹药箱操作。 */
    public void handleInteraction(Player player, int entryId, Action action) {
        if (storage == null) {
            return;
        }
        var contents = storage.getContents();
        if (entryId < 0 || entryId >= contents.size()) {
            return;
        }
        var content = contents.get(entryId);
        if (content.count() <= 0) {
            return;
        }
        int want = action == Action.TAKE_ALL
                ? (int) Math.min(content.count(), Integer.MAX_VALUE)
                : Math.min((int) content.count(), content.sample().getMaxStackSize());
        ItemStack taken = storage.extractAmmo(content.sample(), want, false);
        if (!taken.isEmpty() && !player.getInventory().add(taken)) {
            player.drop(taken, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        refreshMirror();
        player.inventoryMenu.broadcastChanges();
    }

    /** 上方只读预览的格数，界面需要用它区分「存储格」和「玩家背包」。 */
    public static int storageSlotCount() {
        return STORAGE_SLOTS;
    }

    /** 服务端推来的聚合内容直接覆盖本地镜像（客户端只读展示用）。 */
    public void applyServerContents(java.util.List<AmmoStorageEntry> entries) {
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            mirror.setItem(i, ItemStack.EMPTY);
        }
        for (AmmoStorageEntry entry : entries) {
            if (entry.id() < 0 || entry.id() >= STORAGE_SLOTS || entry.count() <= 0) {
                continue;
            }
            mirror.setItem(entry.id(), entry.sample().copyWithCount((int) Math.min(entry.count(), 99)));
        }
    }

    public AmmoStorageBlockEntity getStorage() {
        return storage;
    }

    /** 界面刷新时重新镜像一次存储内容。 */
    public void refreshMirror() {
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            mirror.setItem(i, ItemStack.EMPTY);
        }
        if (storage == null) {
            return;
        }
        int slot = 0;
        for (AmmoStorageInventory.Content content : storage.getContents()) {
            if (slot >= STORAGE_SLOTS) {
                break;
            }
            if (content.count() > 0 && !content.sample().isEmpty()) {
                mirror.setItem(slot, content.sample().copyWithCount((int) Math.min(content.count(), 99)));
            }
            slot++;
        }
    }
}
