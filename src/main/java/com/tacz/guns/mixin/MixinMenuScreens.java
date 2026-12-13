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
        tacz$register(registry, ModMenus.GUN_SMITH_TABLE.get(), GunSmithTableScreen::new);
        tacz$register(registry, ModMenus.AMMO_STORAGE.get(), AmmoStorageScreen::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    /**
     * 注意方法名必须带 {@code tacz$} 前缀。
     *
     * <p>Mixin 会把 mixin 类里与目标类「同名同描述符」的方法当作 overwrite；这里原本叫
     * {@code register}，与 {@code MenuScreens.register} 撞名撞签名，而目标是 public、
     * 本地是 private，于是以「不能降低可见性」直接让客户端在 bootstrap 阶段崩掉。</p>
     */
    private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void tacz$register(
            WritableRegistry<MenuScreens.ScreenConstructor<?, ?>> registry,
            net.minecraft.world.inventory.MenuType<? extends M> type,
            MenuScreens.ScreenConstructor<M, U> constructor) {
        MenuScreens.register((WritableRegistry) registry, type, constructor);
    }
}
