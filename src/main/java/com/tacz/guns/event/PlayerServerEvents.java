package com.tacz.guns.event;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.config.common.GunConfig;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.resource.pojo.data.gun.FeedType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** 重生自动换弹、重生/跨维度时刷新枪械状态。 */
public final class PlayerServerEvents {
    private PlayerServerEvents() {
    }

    public static void init() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (alive) {
                return;
            }
            if (GunConfig.AUTO_RELOAD_WHEN_RESPAWN.get()) {
                reloadAllGuns(newPlayer);
            }
            refreshGunOperator(newPlayer);
        });
        // 跨维度时服务端会新建 ServerPlayer 并从旧的复制数据，这里刷新枪械操作器状态。
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> refreshGunOperator(newPlayer));
    }

    private static void refreshGunOperator(ServerPlayer player) {
        if (player.getMainHandItem().getItem() instanceof IGun) {
            IGunOperator.fromLivingEntity(player).initialData();
        }
    }

    private static void reloadAllGuns(ServerPlayer player) {
        for (ItemStack itemStack : player.getInventory()) {
            if (!(itemStack.getItem() instanceof IGun)) {
                continue;
            }
            ModernKineticGunScriptAPI api = new ModernKineticGunScriptAPI();
            api.setItemStack(itemStack);
            api.setShooter(player);
            if (api.getGunIndex() == null) {
                continue;
            }
            FeedType feedType = api.getGunIndex().getGunData().getReloadData().getType();
            if (feedType == FeedType.INVENTORY) {
                continue;
            }
            boolean isFuel = feedType == FeedType.FUEL;
            int needAmmoCount = api.getNeededAmmoAmount();
            if (player.isCreative()) {
                api.putAmmoInMagazine(needAmmoCount);
            } else {
                int consumed = api.consumeAmmoFromPlayer(isFuel ? 1 : needAmmoCount);
                api.putAmmoInMagazine(isFuel ? needAmmoCount * consumed : consumed);
            }
        }
    }
}
