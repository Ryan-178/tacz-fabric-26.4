package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.registry.DeferredRegister;
import com.tacz.guns.fabric.registry.RegistryEntry;
import com.tacz.guns.inventory.AmmoStorageMenu;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** 容器菜单注册。 */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(BuiltInRegistries.MENU, GunMod.MOD_ID);

    public static final RegistryEntry<MenuType<GunSmithTableMenu>> GUN_SMITH_TABLE =
            MENUS.register("gun_smith_table", () -> new MenuType<>(GunSmithTableMenu::new, FeatureFlags.VANILLA_SET));

    public static final RegistryEntry<MenuType<AmmoStorageMenu>> AMMO_STORAGE =
            MENUS.register("ammo_storage", () -> new MenuType<>(AmmoStorageMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {
    }

    public static void register() {
        MENUS.register();
    }
}
