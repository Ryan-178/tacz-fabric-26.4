package com.tacz.guns.mixin;

import com.tacz.guns.client.gui.AmmoStorageScreen;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.inventory.AmmoStorageMenu;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让 TACZ 的容器能打开界面。
 *
 * <p><b>为什么不用 {@code MenuScreens.bootstrap}：</b>那个方法跑在
 * {@code BuiltInClientRegistries.bootStrap} 里，比任何 mod 的 {@code onInitialize} 都早，
 * 往它的注册表里写 {@code ScreenConstructor} 必须拿到 {@code MenuType} 实例，
 * 而那时 {@code tacz:gun_smith_table} 还不在注册表里（实机表现为
 * {@code Registry entry tacz:gun_smith_table is not registered yet} 直接崩在启动阶段）。</p>
 *
 * <p><b>改成拦 {@code create}：</b>{@code MenuScreens.create(MenuType, Minecraft, int, Component)}
 * 是「服务端说打开某个菜单 → 客户端造界面」的唯一入口，只会在真正要开界面时被调用。
 * 这里按注册 id 判断是不是自己的菜单，是就自己 new 界面并 {@code setScreenAndShow}，
 * 再取消原版逻辑（原版找不到 constructor 只会打一行 warn，什么都不会显示）。</p>
 */
@Mixin(MenuScreens.class)
public abstract class MixinMenuScreens {

    // 注意：Mixin 会丢弃 mixin 类的静态初始化器，所以这里不能写成 static final 的常量字段，
    // 必须在方法里现算，否则字段永远是 null。

    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void tacz$createScreen(MenuType<?> menuType, Minecraft minecraft, int windowId,
                                          Component title, CallbackInfo ci) {
        Identifier id = BuiltInRegistries.MENU.getKey(menuType);
        Identifier gunSmithTableId = Identifier.fromNamespaceAndPath("tacz", "gun_smith_table");
        Identifier ammoStorageId = Identifier.fromNamespaceAndPath("tacz", "ammo_storage");
        if (id == null) {
            return;
        }
        Inventory inventory = minecraft.player == null ? null : minecraft.player.getInventory();
        if (inventory == null) {
            return;
        }
        if (gunSmithTableId.equals(id) && menuType.create(windowId, inventory) instanceof GunSmithTableMenu menu) {
            minecraft.setScreenAndShow(new GunSmithTableScreen(menu, inventory, title));
            ci.cancel();
        } else if (ammoStorageId.equals(id) && menuType.create(windowId, inventory) instanceof AmmoStorageMenu menu) {
            minecraft.setScreenAndShow(new AmmoStorageScreen(menu, inventory, title));
            ci.cancel();
        }
    }
}
