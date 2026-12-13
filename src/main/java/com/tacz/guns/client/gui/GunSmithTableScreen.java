package com.tacz.guns.client.gui;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.crafting.GunSmithTableRecipeManager;
import com.tacz.guns.crafting.TableMaterial;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 工作台界面。
 *
 * <p>左边是配方列表（可滚动），右边是选中配方的材料清单与产物。材料直接从背包扣，
 * 所以没有输入格子；点产物槽取走时由菜单统一校验并扣材料。</p>
 *
 * <p>26.4 的界面改成了「抽状态 + 提交」两段式：所有绘制都发生在
 * {@link #extractRenderState(GuiGraphicsExtractor)}，父类负责槽位与标签。</p>
 */
public class GunSmithTableScreen extends AbstractContainerScreen<GunSmithTableMenu> {
    private static final int BG = 0xC0101010;
    private static final int BORDER = 0xFF8B8B8B;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 18;
    private static final int ROW_HEIGHT = 12;
    private static final int VISIBLE_ROWS = 12;
    private static final int LIST_WIDTH = 96;
    private static final int COLOR_TEXT = 0xFFE0E0E0;
    private static final int COLOR_DIM = 0xFF9A9A9A;
    private static final int COLOR_MISSING = 0xFFFF6060;
    private static final int COLOR_SELECTED = 0xFF3A6EA5;

    private final List<GunSmithTableRecipe> recipes;
    private int scroll;

    public GunSmithTableScreen(GunSmithTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 240, 222);
        this.recipes = GunSmithTableRecipeManager.getAll();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 130;
        if (menu.getSelected() == null) {
            menu.selectFirstCraftable();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.fill(this.leftPos - 2, this.topPos - 2,
                this.leftPos + this.imageWidth + 2, this.topPos + this.imageHeight + 2, BORDER);
        graphics.fill(this.leftPos, this.topPos,
                this.leftPos + this.imageWidth, this.topPos + this.imageHeight, BG);
        super.extractRenderState(graphics);

        var font = this.font;
        GunSmithTableRecipe selected = this.menu.getSelected();

        // 配方列表
        int maxScroll = Math.max(0, recipes.size() - VISIBLE_ROWS);
        this.scroll = Math.min(this.scroll, maxScroll);
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int index = row + this.scroll;
            if (index >= recipes.size()) {
                break;
            }
            GunSmithTableRecipe recipe = recipes.get(index);
            int y = this.topPos + LIST_Y + row * ROW_HEIGHT;
            boolean isSelected = recipe.equals(selected);
            boolean craftable = GunSmithTableRecipeManager.canCraft(this.minecraft.player, recipe);
            if (isSelected) {
                graphics.fill(this.leftPos + LIST_X - 1, y - 1,
                        this.leftPos + LIST_X + LIST_WIDTH, y + ROW_HEIGHT - 2, COLOR_SELECTED);
            }
            String name = shortName(recipe.result().id());
            int color = isSelected ? 0xFFFFFFFF : (craftable ? COLOR_TEXT : COLOR_DIM);
            graphics.text(font, name, this.leftPos + LIST_X + 2, y, color, false);
        }

        // 右侧材料与产物
        int panelX = this.leftPos + 118;
        if (selected == null) {
            graphics.text(font, Component.translatable("gui.tacz.gun_smith_table.empty"),
                    panelX, this.topPos + LIST_Y, COLOR_DIM, false);
            return;
        }
        graphics.text(font, shortName(selected.result().id()), panelX, this.topPos + LIST_Y - 2, COLOR_TEXT, false);
        int line = 0;
        for (TableMaterial material : selected.materials()) {
            int y = this.topPos + LIST_Y + 14 + line * 11;
            int have = countMaterial(material);
            boolean enough = have >= material.getCount();
            String text = material.describe() + "  " + Math.min(have, 999) + "/" + material.getCount();
            graphics.text(font, text, panelX, y, enough ? COLOR_TEXT : COLOR_MISSING, false);
            line++;
            if (line >= 8) {
                break;
            }
        }
        ItemStack output = selected.getOutput();
        if (!output.isEmpty()) {
            String out = "→ " + output.getHoverName().getString() + " x" + output.getCount();
            graphics.text(font, out, panelX, this.topPos + LIST_Y + 14 + 9 * 11, COLOR_TEXT, false);
        }
    }

    private int countMaterial(TableMaterial material) {
        var inventory = this.minecraft.player.getInventory();
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (material.test(inventory.getItem(slot))) {
                total += inventory.getItem(slot).getCount();
            }
        }
        return total;
    }

    private static String shortName(Identifier id) {
        return id == null ? "?" : id.getPath();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX >= this.leftPos + LIST_X - 1 && mouseX <= this.leftPos + LIST_X + LIST_WIDTH
                && mouseY >= this.topPos + LIST_Y - 1
                && mouseY <= this.topPos + LIST_Y + VISIBLE_ROWS * ROW_HEIGHT) {
            int row = (int) ((mouseY - (this.topPos + LIST_Y)) / ROW_HEIGHT);
            int index = row + this.scroll;
            if (index >= 0 && index < recipes.size()) {
                if (this.minecraft.gameMode != null) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, index);
                }
                return true;
            }
        }
        // 点产物格 = 合成一次（材料与产物都在服务端处理）。
        var current = this.menu.getSelected();
        if (current != null
                && mouseX >= this.leftPos + 126 && mouseX <= this.leftPos + 158
                && mouseY >= this.topPos + 82 && mouseY <= this.topPos + 114) {
            com.tacz.guns.network.NetworkHandler.sendToServer(
                    new com.tacz.guns.network.message.ClientMessageCraft(current.id(), this.menu.containerId));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, recipes.size() - VISIBLE_ROWS);
        this.scroll = Math.max(0, Math.min(maxScroll, this.scroll - (int) Math.signum(scrollY)));
        return true;
    }
}
