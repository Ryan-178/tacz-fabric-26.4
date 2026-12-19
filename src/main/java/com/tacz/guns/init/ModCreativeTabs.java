package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.GunTabType;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.item.AmmoBoxItem;
import com.tacz.guns.item.AmmoItem;
import com.tacz.guns.item.AttachmentItem;
import com.tacz.guns.item.GunSmithTableItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import com.tacz.guns.fabric.registry.DeferredRegister;
import com.tacz.guns.fabric.registry.RegistryEntry;

@SuppressWarnings("all")
public class ModCreativeTabs {
    /**
     * 往创造栏里放物品。
     *
     * <p>26.4 的 {@code CreativeModeTab.ItemDisplayBuilder.accept} 硬性要求
     * {@code stack.getCount() == 1}，否则抛 {@code IllegalArgumentException: Stack size must be exactly 1}。
     * 而我们的 {@code fillItemCategory()} 会把解析失败的条目退成 {@code ItemStack.EMPTY}
     * （count 0），也可能带着 builder 的 count 出来。这里统一过滤 + 归一，避免整个创造栏构建失败
     * ——那会让「打开创造物品栏」直接崩客户端。</p>
     */
    private static void acceptAll(CreativeModeTab.Output output, Iterable<ItemStack> stacks) {
        int seen = 0, accepted = 0;
        for (ItemStack stack : stacks) {
            seen++;
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            if (stack.getCount() == 1) {
                output.accept(stack);
                accepted++;
            } else {
                ItemStack copy = stack.copy();
                copy.setCount(1);
                output.accept(copy);
                accepted++;
            }
        }
    }

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, GunMod.MOD_ID);

    public static RegistryEntry<CreativeModeTab> OTHER_TAB = TABS.register("other", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 14)
            .title(Component.translatable("itemGroup.tab.tacz.other"))
            .icon(() -> ModItems.GUN_SMITH_TABLE.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                acceptAll(output, GunSmithTableItem.fillItemCategory());
                output.accept(ModItems.TARGET.get());
                output.accept(ModItems.STATUE.get());
                output.accept(ModItems.GUN_PEGBOARD.get());
                output.accept(ModItems.GLOW_GUN_PEGBOARD.get());
                output.accept(ModItems.AMMO_STORAGE.get());
                output.accept(ModItems.AMMO_STORAGE_GOLD.get());
                output.accept(ModItems.AMMO_STORAGE_DIAMOND.get());
                output.accept(ModItems.GUN_DISPLAY_CASE.get());
                output.accept(ModItems.TARGET_MINECART.get());
                AmmoBoxItem.fillItemCategory(output);
            }).build());

    public static RegistryEntry<CreativeModeTab> AMMO_TAB = TABS.register("ammo", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 15)
            .title(Component.translatable("itemGroup.tab.tacz.ammo"))
            .icon(() -> AmmoItemBuilder.create().setId(DefaultAssets.DEFAULT_AMMO_ID).build())
            .displayItems((parameters, output) -> acceptAll(output, AmmoItem.fillItemCategory())).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_SCOPE_TAB = TABS.register("scope", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 8)
            .title(Component.translatable("tacz.type.scope.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "scope_acog_ta31")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.SCOPE))).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_MUZZLE_TAB = TABS.register("muzzle", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 9)
            .title(Component.translatable("tacz.type.muzzle.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "muzzle_compensator_trident")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.MUZZLE))).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_STOCK_TAB = TABS.register("stock", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 10)
            .title(Component.translatable("tacz.type.stock.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "stock_militech_b5")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.STOCK))).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_GRIP_TAB = TABS.register("grip", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 11)
            .title(Component.translatable("tacz.type.grip.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "grip_magpul_afg_2")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.GRIP))).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_EXTENDED_MAG_TAB = TABS.register("extended_mag", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 12)
            .title(Component.translatable("tacz.type.extended_mag.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "extended_mag_3")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.EXTENDED_MAG))).build());

    public static RegistryEntry<CreativeModeTab> ATTACHMENT_LASER_TAB = TABS.register("laser", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 13)
            .title(Component.translatable("tacz.type.laser.name"))
            .icon(() -> AttachmentItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "laser_compact")).build())
            .displayItems((parameters, output) -> acceptAll(output, AttachmentItem.fillItemCategory(AttachmentType.LASER))).build());

    public static RegistryEntry<CreativeModeTab> GUN_PISTOL_TAB = TABS.register("pistol", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0)
            .title(Component.translatable("tacz.type.pistol.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "glock_17")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.PISTOL))).build());

    public static RegistryEntry<CreativeModeTab> GUN_SNIPER_TAB = TABS.register("sniper", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 1)
            .title(Component.translatable("tacz.type.sniper.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "ai_awp")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.SNIPER))).build());

    public static RegistryEntry<CreativeModeTab> GUN_DMR_TAB = TABS.register("dmr", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 2)
            .title(Component.translatable("tacz.type.dmr.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "mk14")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.DMR))).build());

    public static RegistryEntry<CreativeModeTab> GUN_RIFLE_TAB = TABS.register("rifle", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 3)
            .title(Component.translatable("tacz.type.rifle.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "ak47")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.RIFLE))).build());

    public static RegistryEntry<CreativeModeTab> GUN_SHOTGUN_TAB = TABS.register("shotgun", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 4)
            .title(Component.translatable("tacz.type.shotgun.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "db_short")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.SHOTGUN))).build());

    public static RegistryEntry<CreativeModeTab> GUN_SMG_TAB = TABS.register("smg", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 5)
            .title(Component.translatable("tacz.type.smg.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "hk_mp5a5")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.SMG))).build());

    public static RegistryEntry<CreativeModeTab> GUN_RPG_TAB = TABS.register("rpg", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 6)
            .title(Component.translatable("tacz.type.rpg.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "rpg7")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.RPG))).build());

    public static RegistryEntry<CreativeModeTab> GUN_MG_TAB = TABS.register("mg", () -> new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 7)
            .title(Component.translatable("tacz.type.mg.name"))
            .icon(() -> GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "m249")).build())
            .displayItems((parameters, output) -> acceptAll(output, AbstractGunItem.fillItemCategory(GunTabType.MG))).build());
}
