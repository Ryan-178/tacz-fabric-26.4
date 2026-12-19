package com.tacz.guns.entity.shooter;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.item.IGun;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.luaj.vm2.LuaError;

import javax.annotation.Nullable;
import java.util.function.Supplier;

// 兜底，防止脚本爆炸连服务端一起扬了
public class GunScriptGuard {
    private GunScriptGuard() {
    }

    public static void run(ShooterDataHolder data, LivingEntity shooter, @Nullable Identifier gunId,
                           String operation, Runnable action) {
        run(data, shooter, gunId, operation, () -> {
            action.run();
            return null;
        }, null);
    }

    public static <T> T run(ShooterDataHolder data, LivingEntity shooter, @Nullable Identifier gunId,
                            String operation, Supplier<T> action, T fallback) {
        if (data.gunScriptFailed) {
            return fallback;
        }
        if (gunId == null || !gunId.equals(data.currentGunId)) {
            // 每秒都会被 tick_reload 调用一次，只在真正的操作被拒时留一行 debug。
            if (!"tick_reload".equals(operation)) {
                GunMod.LOGGER.debug("[TACZ] 拒绝枪械操作 {}：gunId={} current={}", operation, gunId, data.currentGunId);
            }
            return fallback;
        }
        ItemStack current = data.currentGunItem == null ? ItemStack.EMPTY : data.currentGunItem.get();
        if (!hasGunId(current, gunId) || !hasGunId(shooter.getMainHandItem(), gunId)) {
            data.cancelGunScriptState();
            return fallback;
        }
        try {
            T result = action.get();
            return data.gunScriptFailed ? fallback : result;
        } catch (LuaError exception) {
            data.cancelGunScriptState();
            data.gunScriptFailed = true;
            GunMod.LOGGER.error("Gun script failed for {} during {} (entity {}); paused until next draw",
                    gunId, operation, shooter.getUUID(), exception);
            return fallback;
        }
    }

    private static boolean hasGunId(@Nullable ItemStack stack, Identifier gunId) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        return gun != null && gunId.equals(gun.getGunId(stack));
    }
}
