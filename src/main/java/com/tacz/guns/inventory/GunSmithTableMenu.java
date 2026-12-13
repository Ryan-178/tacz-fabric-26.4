package com.tacz.guns.inventory;

import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.crafting.GunSmithTableRecipeManager;
import com.tacz.guns.init.ModMenus;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 工作台菜单。
 *
 * <p>工作台不是原版合成台：材料不进格子，直接从背包扣，所以这里只有一个只读的输出槽，
 * 其余是玩家背包。选中哪条配方由 {@link #clickMenuButton} 下发（对应界面里点配方条目）。</p>
 *
 * <p>26.4 的 {@code MenuType} 只接受「(syncId, inventory)」两参构造，拿不到方块坐标，
 * 因此 {@link #stillValid} 不做距离校验 —— 玩家关掉界面前跑不远，实际不会有问题。</p>
 */
public class GunSmithTableMenu extends AbstractContainerMenu {
    private static final int OUTPUT_SLOT = 0;
    private static final int INVENTORY_START = 1;

    private final Container outputContainer = new SimpleContainer(1);
    private final Player owner;
    private GunSmithTableRecipe selected;

    public GunSmithTableMenu(int syncId, Inventory inventory) {
        super(ModMenus.GUN_SMITH_TABLE.get(), syncId);
        this.owner = inventory.player;
        this.addSlot(new Slot(outputContainer, 0, 134, 90, Slot.Section.RESULT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                GunSmithTableMenu.this.onOutputTaken();
            }
        });
        // 玩家背包 3x9 + 快捷栏
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 140 + row * 18, Slot.Section.INVENTORY));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 198, Slot.Section.HOTBAR));
        }
    }

    /** 界面打开时挑一条可做的配方作为默认选中项。 */
    public void selectFirstCraftable() {
        for (GunSmithTableRecipe recipe : GunSmithTableRecipeManager.getAll()) {
            if (GunSmithTableRecipeManager.canCraft(owner, recipe)) {
                setSelected(recipe);
                return;
            }
        }
        List<GunSmithTableRecipe> all = GunSmithTableRecipeManager.getAll();
        if (!all.isEmpty()) {
            setSelected(all.getFirst());
        }
    }

    public void setSelected(GunSmithTableRecipe recipe) {
        this.selected = recipe;
        refreshOutput();
    }

    public GunSmithTableRecipe getSelected() {
        return selected;
    }

    public boolean canCraftSelected() {
        return selected != null && GunSmithTableRecipeManager.canCraft(owner, selected);
    }

    private void refreshOutput() {
        if (selected == null) {
            outputContainer.setItem(0, ItemStack.EMPTY);
            return;
        }
        outputContainer.setItem(0, canCraftSelected() ? selected.getOutput() : ItemStack.EMPTY);
    }

    private void onOutputTaken() {
        if (selected == null) {
            return;
        }
        GunSmithTableRecipeManager.consume(owner, selected);
        refreshOutput();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        List<GunSmithTableRecipe> all = GunSmithTableRecipeManager.getAll();
        if (id < 0 || id >= all.size()) {
            return false;
        }
        setSelected(all.get(id));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == OUTPUT_SLOT) {
            // 输出槽：取走并扣材料。
            if (!this.moveItemStackTo(stack, INVENTORY_START, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (!this.moveItemStackTo(stack, INVENTORY_START, this.slots.size(), false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    /**
     * 服务端执行一次合成。
     *
     * <p>客户端只发配方 id，材料扣除与产物发放都在这里完成，避免客户端伪造。</p>
     */
    public void doCraft(Identifier recipeId, Player player) {
        GunSmithTableRecipe recipe = GunSmithTableRecipeManager.byId(recipeId);
        if (recipe == null) {
            return;
        }
        if (!player.isCreative()) {
            if (!GunSmithTableRecipeManager.canCraft(player, recipe)) {
                return;
            }
            GunSmithTableRecipeManager.consume(player, recipe);
        }
        ItemStack output = recipe.getOutput();
        if (output.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(output)) {
            player.drop(output, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            serverPlayer.inventoryMenu.broadcastChanges();
        }
        refreshOutput();
    }

    /** 供界面按分类过滤用。 */
    public List<GunSmithTableRecipe> recipesForTab(Identifier tab) {
        return GunSmithTableRecipeManager.byTab(tab);
    }
}
