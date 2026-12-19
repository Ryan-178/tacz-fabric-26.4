package com.tacz.guns;

import com.tacz.guns.config.ClientConfig;
import com.tacz.guns.config.CommonConfig;
import com.tacz.guns.config.ServerConfig;
import com.tacz.guns.fabric.config.ModConfigRegistry;
import com.tacz.guns.init.ModSounds;
import com.tacz.guns.init.ModParticles;
import com.tacz.guns.network.NetworkHandler;
import net.minecraft.resources.Identifier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.tacz.guns.fabric.registry.DeferredRegister;

/**
 * TACZ 的 Fabric 26.4 入口（对应 1.20.1 的 {@code @Mod(GunMod.MOD_ID)} 构造器）。
 *
 * <p>1.20.1 的初始化顺序是：注册三份 ForgeConfigSpec → 判定 Dist → 在 MOD 事件总线上注册
 * 各个 DeferredRegister → 注册默认枪包资源。Fabric 没有 Mod 事件总线，
 * 顺序改成：配置 → 环境判定 → 各注册器 {@code register()} → 网络信道 seal()。</p>
 *
 * <p><b>迁移状态见 MIGRATION.md</b>：本文件里的 TODO 段落是尚未移植的注册项，
 * 它们依赖的类和玩法层一起被划到后续阶段。</p>
 */
public class GunMod implements ModInitializer {
    public static final String MOD_ID = "tacz";
    /** 与 build.gradle 的 version 保持一致，供 /tacz status 展示。 */
    public static final String VERSION = "1.2.0-fabric-26.4";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    /** 默认模型包文件夹 */
    public static final String DEFAULT_GUN_PACK_NAME = "tacz_default_gun";

    private static volatile boolean initialized;

    /** 对应 1.20.1 的 CommonRegistry.isLoadComplete()：初始化阶段结束后为 true。 */
    public static boolean isInitialized() {
        return initialized;
    }

    public static boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public void onInitialize() {
        // 配件属性修饰器必须在任何枪包数据解析之前注册，否则：
        // AttachmentDataManager.initModifiers 遍历空表 → 配件数据没有任何 modifier；
        // AttachmentCacheProperty.eval 写入空表 → getCache() 取到 null 直接 NPE。
        com.tacz.guns.resource.modifier.AttachmentPropertyManager.registerModifier();
        ModConfigRegistry.register(ModConfigRegistry.Type.COMMON, CommonConfig.init());
        ModConfigRegistry.register(ModConfigRegistry.Type.SERVER, ServerConfig.init());
        if (isClient()) {
            ModConfigRegistry.register(ModConfigRegistry.Type.CLIENT, ClientConfig.init());
        }
        // 配置读取缓存必须等 ForgeConfigAPIPort 真正加载完 TOML 之后再初始化，
        // 这里只挂生命周期回调；直接初始化会在启动阶段抛 "config is not loaded"。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(
                server -> com.tacz.guns.config.util.ConfigCaches.init());
        // ForgeConfigAPIPort 加载/重载（包括客户端从服务端收到 SYNCED 配置）后刷新读取缓存。
        fuzs.forgeconfigapiport.fabric.api.v6.ModConfigEvents.loading(MOD_ID).register(
                config -> com.tacz.guns.config.util.ConfigCaches.reload());
        fuzs.forgeconfigapiport.fabric.api.v6.ModConfigEvents.reloading(MOD_ID).register(
                config -> com.tacz.guns.config.util.ConfigCaches.reload());

        // ---- 注册器（顺序与 1.20.1 一致：方块先于物品，因为方块物品要引用方块）----
        // 之前这些调用全被注释掉了，导致 tacz:modern_kinetic_gun 之类的注册项根本不存在，
        // 创造模式刷不出任何枪。这是「能玩」的第一道门，必须先开。
        com.tacz.guns.init.ModBlocks.BLOCKS.register();
        com.tacz.guns.init.ModBlocks.TILE_ENTITIES.register();
        com.tacz.guns.init.ModItems.ITEMS.register();
        // Forge 用 RegisterEvent 通知「物品已全部注册」，Fabric 没有这一步，必须显式调用；
        // 漏掉它的后果是 GunItemManager 里一把枪都没有，所有枪都构建成 EMPTY ——
        // 创造栏看起来「一把枪都没有」，日志里却只有一行空列表。
        com.tacz.guns.init.ModItems.onItemRegister();
        com.tacz.guns.init.ModEntities.ENTITY_TYPES.register();
        com.tacz.guns.init.ModAttributes.ATTRIBUTES.register();
        com.tacz.guns.init.ModCreativeTabs.TABS.register();
        com.tacz.guns.init.ModMenus.register();
        ModSounds.SOUNDS.register();
        ModParticles.init();
        com.tacz.guns.init.ModRecipes.register();
        com.tacz.guns.advancement.TargetHitTrigger.register();
        com.tacz.guns.advancement.GunRefitTrigger.register();
        com.tacz.guns.event.AmmoBlockHitEvents.init();
        com.tacz.guns.event.GunSoundAngerEvent.init();
        com.tacz.guns.event.PlayerServerEvents.init();


        com.tacz.guns.fabric.port.StackData.init();
        NetworkHandler.init();
        com.tacz.guns.event.SyncedEntityDataEvents.init();
        net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY_DROPS.register(
                (holder, context, drops) -> com.tacz.guns.loot.LootInjectionManager.modifyDrops(holder, context, drops));
        com.tacz.guns.command.PortStatusCommand.register();

        // 枪包：作为内置数据包挂载，服务端资源重载时解析成索引与数据。
        // 1.20.1 是启动时把 jar 里的枪包导出到 config/tacz/ 再当文件夹资源包挂载；
        // 26.4 直接把它放进 jar 的 resourcepacks/，让资源加载器自己找到，
        // 少一次磁盘写入，也不会因为用户删了 config 目录就没了默认枪械。
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, DEFAULT_GUN_PACK_NAME),
                net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
                net.minecraft.network.chat.Component.literal("TACZ Default Gun Pack"),
                net.fabricmc.fabric.api.resource.ResourcePackActivationType.ALWAYS_ENABLED);
        com.tacz.guns.resource.CommonAssetsManager.registerFabricListeners();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(
                server -> com.tacz.guns.debug.CreativeSelfCheck.run());

        initialized = true;
        // 启动自检：这几个 id 必须真的进了注册表，否则客户端会表现为「创造栏里没有枪」，
        // 而日志里看不出任何异常。26.4 的注册表 bootstrap 时机和 1.20.1 不同，这一行用来定位。
        Identifier gunItem = Identifier.fromNamespaceAndPath(MOD_ID, "modern_kinetic_gun");
        Identifier smithTable = Identifier.fromNamespaceAndPath(MOD_ID, "gun_smith_table");
        LOGGER.info("[TACZ] Fabric 26.4 初始化完成：物品 {} / 菜单 {}",
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(gunItem) != null ? "已注册" : "缺失",
                net.minecraft.core.registries.BuiltInRegistries.MENU.getValue(smithTable) != null ? "已注册" : "缺失");
    }
}
