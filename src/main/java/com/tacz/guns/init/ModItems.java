package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.item.gun.GunItemManager;
import com.tacz.guns.item.*;
import com.tacz.guns.fabric.registry.ItemProps;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import com.tacz.guns.fabric.registry.DeferredRegister;
import com.tacz.guns.fabric.registry.RegistryEntry;
import net.minecraft.core.registries.BuiltInRegistries;
public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, GunMod.MOD_ID);

    public static RegistryEntry<ModernKineticGunItem> MODERN_KINETIC_GUN = ITEMS.register("modern_kinetic_gun", ModernKineticGunItem::new);

//    public static RegistryEntry<ThrowableItem> M67 = ITEMS.register("m67", ThrowableItem::new);

    public static RegistryEntry<Item> AMMO = ITEMS.register("ammo", AmmoItem::new);
    public static RegistryEntry<AttachmentItem> ATTACHMENT = ITEMS.register("attachment", AttachmentItem::new);

    public static RegistryEntry<GunSmithTableItem> GUN_SMITH_TABLE = ITEMS.register("gun_smith_table", () -> new DefaultTableItem(ModBlocks.GUN_SMITH_TABLE.get()));
    public static RegistryEntry<GunSmithTableItem> WORKBENCH_111 = ITEMS.register("workbench_a", () -> new GunSmithTableItem(ModBlocks.WORKBENCH_111.get()));
    public static RegistryEntry<GunSmithTableItem> WORKBENCH_211 = ITEMS.register("workbench_b", () -> new GunSmithTableItem(ModBlocks.WORKBENCH_211.get()));
    public static RegistryEntry<GunSmithTableItem> WORKBENCH_121 = ITEMS.register("workbench_c", () -> new GunSmithTableItem(ModBlocks.WORKBENCH_121.get()));


    public static RegistryEntry<Item> TARGET = ITEMS.register("target", () -> new BlockItem(ModBlocks.TARGET.get(), ItemProps.of()));
    public static RegistryEntry<Item> STATUE = ITEMS.register("statue", () -> new BlockItem(ModBlocks.STATUE.get(), ItemProps.of()));
    public static RegistryEntry<Item> GUN_PEGBOARD = ITEMS.register("gun_pegboard", () -> new GunPegboardItem(ModBlocks.GUN_PEGBOARD.get(), ItemProps.of()));
    public static RegistryEntry<Item> GLOW_GUN_PEGBOARD = ITEMS.register("glow_gun_pegboard", () -> new GunPegboardItem(ModBlocks.GLOW_GUN_PEGBOARD.get(), ItemProps.of()));
    public static RegistryEntry<Item> AMMO_STORAGE = ITEMS.register("ammo_storage", () -> new AmmoStorageBlockItem(ModBlocks.AMMO_STORAGE.get()));
    public static RegistryEntry<Item> AMMO_STORAGE_GOLD = ITEMS.register("ammo_storage_gold", () -> new AmmoStorageBlockItem(ModBlocks.AMMO_STORAGE_GOLD.get()));
    public static RegistryEntry<Item> AMMO_STORAGE_DIAMOND = ITEMS.register("ammo_storage_diamond", () -> new AmmoStorageBlockItem(ModBlocks.AMMO_STORAGE_DIAMOND.get()));
    public static RegistryEntry<Item> GUN_DISPLAY_CASE = ITEMS.register("gun_display_case", () -> new BlockItem(ModBlocks.GUN_DISPLAY_CASE.get(), ItemProps.of()) {
        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
                                    java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
            tooltip.accept(Component.translatable("tooltip.tacz.gun_display_case").withStyle(ChatFormatting.GRAY));
        }
    });
    public static RegistryEntry<Item> AMMO_BOX = ITEMS.register("ammo_box", AmmoBoxItem::new);
    public static RegistryEntry<Item> TARGET_MINECART = ITEMS.register("target_minecart", TargetMinecartItem::new);
    /** 对应 Forge 的 RegisterEvent：物品全部注册之后把“枪械名字 → 注册项”登记给 GunItemManager。 */
    public static void onItemRegister() {
        GunItemManager.registerGunItem(ModernKineticGunItem.TYPE_NAME, MODERN_KINETIC_GUN);
    }
}
