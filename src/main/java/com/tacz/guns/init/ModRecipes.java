package com.tacz.guns.init;

import com.mojang.serialization.MapCodec;
import com.tacz.guns.GunMod;
import com.tacz.guns.crafting.AmmoStorageUpgradeRecipe;
import com.tacz.guns.crafting.GunPegboardDyeRecipe;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 原版合成台里的 TACZ 特殊配方序列化器（26.4 的配方也走注册表 + Codec）。
 * 两个配方都不依赖 JSON 字段，所以用 unit codec；配方差异由合成格内容决定。
 */
public final class ModRecipes {
    public static final RecipeSerializer<AmmoStorageUpgradeRecipe> AMMO_STORAGE_UPGRADE_SERIALIZER = register(
            "ammo_storage_upgrade", AmmoStorageUpgradeRecipe.INSTANCE,
            MapCodec.unit(AmmoStorageUpgradeRecipe.INSTANCE),
            StreamCodec.unit(AmmoStorageUpgradeRecipe.INSTANCE));

    public static final RecipeSerializer<GunPegboardDyeRecipe> GUN_PEGBOARD_DYE_SERIALIZER = register(
            "gun_pegboard_dye", GunPegboardDyeRecipe.INSTANCE,
            MapCodec.unit(GunPegboardDyeRecipe.INSTANCE),
            StreamCodec.unit(GunPegboardDyeRecipe.INSTANCE));

    private ModRecipes() {
    }

    private static <T extends CustomRecipe> RecipeSerializer<T> register(
            String name, T instance, MapCodec<T> codec, StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, T> streamCodec) {
        return Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                Identifier.fromNamespaceAndPath(GunMod.MOD_ID, name),
                new RecipeSerializer<>(codec, streamCodec));
    }

    public static void register() {
        // 类加载时完成静态注册；显式调用用于保证初始化顺序。
        GunMod.LOGGER.info("[TACZ] 特殊原版配方序列化器已注册: ammo_storage_upgrade / gun_pegboard_dye");
    }
}
