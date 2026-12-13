package com.tacz.guns.client.gui;

import com.tacz.guns.inventory.AmmoStorageMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;

/**
 * 弹药箱界面。
 *
 * <p>上方是按弹药类型聚合的只读预览，下方是玩家背包。点上方任意一格就是把那种弹药
 * 全部取进背包 —— 存储本身是「类型 → 数量」的表，不是可拖拽的格子，所以不用原版
 * 的取放交互，直接走菜单按钮。</p>
 */
public class AmmoStorageScreen extends AbstractContainerScreen<AmmoStorageMenu> {
    private static final int BG = 0xC0101010;
    private static final int BORDER = 0xFF8B8B8B;

    public AmmoStorageScreen(AmmoStorageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 176);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 78;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // 先铺底，再让父类把槽位和标签画上去。
        graphics.fill(this.leftPos - 2, this.topPos - 2,
                this.leftPos + this.imageWidth + 2, this.topPos + this.imageHeight + 2, BORDER);
        graphics.fill(this.leftPos, this.topPos,
                this.leftPos + this.imageWidth, this.topPos + this.imageHeight, BG);
        super.extractRenderState(graphics);
    }

    @Override
    protected void slotClicked(SlotWidget slot, int slotId, int mouseButton, ContainerInput input) {
        // 上方 27 格是只读预览：点击等价于「把这种弹药全取走」。
        int storageIndex = slot == null ? -1 : slot.slot().getContainerSlot();
        if (storageIndex >= 0 && storageIndex < AmmoStorageMenu.storageSlotCount()) {
            if (this.minecraft != null && this.minecraft.gameMode != null) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, storageIndex);
            }
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, input);
    }
}
