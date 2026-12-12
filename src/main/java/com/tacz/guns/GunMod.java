package com.tacz.guns;

import com.tacz.guns.config.ClientConfig;
import com.tacz.guns.config.CommonConfig;
import com.tacz.guns.config.ServerConfig;
import com.tacz.guns.fabric.config.ModConfigRegistry;
import com.tacz.guns.init.ModSounds;
import com.tacz.guns.network.NetworkHandler;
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
        ModConfigRegistry.register(ModConfigRegistry.Type.COMMON, CommonConfig.init());
        ModConfigRegistry.register(ModConfigRegistry.Type.SERVER, ServerConfig.init());
        if (isClient()) {
            ModConfigRegistry.register(ModConfigRegistry.Type.CLIENT, ClientConfig.init());
        }

        // 1.20.1: GunPackLoader.INSTANCE.packType = side.isClient() ? CLIENT_RESOURCES : SERVER_DATA;
        // 26.4: 枪包加载器尚未移植（依赖 PackType + 资源重载事件），见 MIGRATION.md §4.2

        // ---- 已移植的注册器 ----
        ModSounds.SOUNDS.register();

        // ---- 待移植的注册器（按 1.20.1 的顺序排列）----
        // ModBlocks.BLOCKS / ModBlocks.TILE_ENTITIES   —— 方块与方块实体
        // ModCreativeTabs.TABS                          —— 创造模式物品栏
        // ModItems.ITEMS                                —— 物品（依赖 Item + DataComponents 重写）
        // ModEntities.ENTITY_TYPES                      —— 实体
        // ModRecipe.RECIPE_SERIALIZERS / RECIPE_TYPES   —— 配方
        // ModLootModifiers.LOOT_MODIFIER_SERIALIZERS    —— 掉落修饰器（Fabric 无对应机制，需 LootTableEvents）
        // ModContainer.CONTAINER_TYPE                   —— 容器菜单
        // ModParticles.PARTICLE_TYPES                   —— 粒子
        // ModAttributes.ATTRIBUTES                      —— 属性
        // ModPainting.PAINTINGS                         —— 画

        com.tacz.guns.fabric.port.StackData.init();
        NetworkHandler.init();
        com.tacz.guns.event.SyncedEntityDataEvents.init();
        com.tacz.guns.command.PortStatusCommand.register();

        // 1.20.1: registerDefaultExtraGunPack() —— 把内置枪包从 jar 导出到 config/tacz/，依赖 ResourceManager
        // 26.4: ResourceManager 尚未移植，见 MIGRATION.md §4.2

        initialized = true;
        LOGGER.info("[TACZ] Fabric 26.4 bootstrap finished (framework stage)");
    }
}
