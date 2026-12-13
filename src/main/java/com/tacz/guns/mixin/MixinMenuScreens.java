package com.tacz.guns.mixin;

import com.tacz.guns.client.gui.AmmoStorageScreen;
import com.tacz.guns.client.gui.GunSmithTableScreen;
import com.tacz.guns.init.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.WritableRegistry;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4 的菜单界面同样是注册表，{@code MenuScreens.bootstrap} 里一次性写满原版界面，
 * 没有对外暴露的注册方法。这里在末尾把 TACZ 的两个界面写进去。
 */
@Mixin(MenuScreens.class)
public abstract class MixinMenuScreens {

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void tacz$registerScreens(
            WritableRegistry<MenuScreens.ScreenConstructor<?, ?>> registry, CallbackInfo ci) {
        register(registry, ModMenus.GUN_SMITH_TABLE.get(), GunSmithTableScreen::new);
        register(registry, ModMenus.AMMO_STORAGE.get(), AmmoStorageScreen::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(
            WritableRegistry<MenuScreens.ScreenConstructor<?, ?>> registry,
            net.minecraft.world.inventory.MenuType<? extends M> type,
            MenuScreens.ScreenConstructor<M, U> constructor) {
        MenuScreens.register((WritableRegistry) registry, type, constructor);
    }
}
