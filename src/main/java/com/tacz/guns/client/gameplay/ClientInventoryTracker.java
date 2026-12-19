package com.tacz.guns.client.gameplay;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IAnimationItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端「切枪 / 换物品」侦测，对应上游 1.20.1 的 {@code client/event/InventoryEvent}。
 *
 * <p>上游靠 Forge 的客户端 tick 事件监听三种变化——快捷栏选中格变化、选中格的物品变化
 * （拾取/丢弃/副手交换//give 替换）、登出——然后调用
 * {@link IClientPlayerGunOperator#draw(ItemStack)}：重置客户端状态锁、播枪械事件，并给服务端
 * 发 {@code ClientMessagePlayerDrawGun}。</p>
 *
 * <p>这一步<b>缺不得</b>：服务端只有收到 draw 消息才会把「玩家手里这把枪」记进
 * {@code ShooterDataHolder.currentGunItem}，否则服务端 {@code GunScriptGuard} 一律直接回
 * {@code UNKNOWN_FAIL}——表现就是客户端预测开火（后坐、准星扩散、弹壳）全都有，但服务器
 * 不认这一枪，子弹出不去、打不掉血。</p>
 */
public final class ClientInventoryTracker {
    private static int oldHotbarSelected = -1;
    private static ItemStack oldHotbarSelectItem = ItemStack.EMPTY;

    private ClientInventoryTracker() {
    }

    /** 断开连接 / 换世界时清空缓存的选中状态（对应上游 LoggingOut 事件）。 */
    public static void reset() {
        oldHotbarSelected = -1;
        oldHotbarSelectItem = ItemStack.EMPTY;
    }

    /** 每客户端 tick 末尾调用一次。 */
    public static void tick(LocalPlayer player) {
        if (player == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        // 1) 玩家切换了快捷栏选中格。
        if (oldHotbarSelected != inventory.getSelectedSlot()) {
            if (oldHotbarSelected == -1) {
                IClientPlayerGunOperator.fromLocalPlayer(player).draw(ItemStack.EMPTY);
            } else {
                IClientPlayerGunOperator.fromLocalPlayer(player).draw(inventory.getItem(oldHotbarSelected));
            }
            oldHotbarSelected = inventory.getSelectedSlot();
            oldHotbarSelectItem = inventory.getItem(inventory.getSelectedSlot()).copy();
            return;
        }
        // 2) 选中格里的物品变了（拾取 / 丢弃 / 副手交换 / 被指令替换）。
        ItemStack currentItem = inventory.getItem(inventory.getSelectedSlot());
        boolean same;
        if (currentItem.getItem() instanceof IAnimationItem animationItem) {
            same = animationItem.isSame(oldHotbarSelectItem, currentItem);
        } else {
            same = ItemStack.matches(oldHotbarSelectItem, currentItem);
        }
        if (!same) {
            IClientPlayerGunOperator.fromLocalPlayer(player).draw(oldHotbarSelectItem);
        }
        if (!ItemStack.matches(oldHotbarSelectItem, currentItem)) {
            oldHotbarSelectItem = currentItem.copy();
        }
    }
}