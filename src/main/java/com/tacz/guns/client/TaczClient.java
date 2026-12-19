package com.tacz.guns.client;

import com.tacz.guns.client.input.TaczKeyMappings;
import com.tacz.guns.client.resource.index.ClientIndexManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 客户端入口。
 *
 * <p>三件事：注册资源重载（重建枪械索引）、注册枪械按键、每 tick 派发按键动作。</p>
 */
public class TaczClient implements ClientModInitializer {
    public static final String MOD_ID = "tacz";

    /** 资源重载过、但索引还没重建。 */
    private static volatile boolean indexDirty = true;
    /** 模型预热线程只能起一次，避免重复重建时把 CPU 打满。 */
    private static volatile boolean preloadStarted = false;
    /** 上一次「进世界后补建索引」的尝试时间，1 秒限一次。 */
    private static long lastIndexRetry = 0L;

    @Override
    public void onInitializeClient() {
        // 按键必须在这里注册：Fabric 要求早于 GameOptions 初始化。
        TaczKeyMappings.register();
        // 第三人称持枪姿态的内置实现（default / minigun）。
        com.tacz.guns.client.animation.third.ThirdPersonManager.registerDefault();
        // 把 ForgeConfigAPIPort 自带的 NeoForge 风格配置界面接到本模组（ModMenu/模组菜单打开时可用）。
        try {
            fuzs.forgeconfigapiport.fabric.api.v6.client.ConfigScreenFactoryRegistry.INSTANCE.register(
                    MOD_ID, (mod, parent) ->
                            new fuzs.forgeconfigapiport.fabric.neoforge.client.gui.ConfigurationScreen(mod, parent));
        } catch (RuntimeException e) {
            com.tacz.guns.GunMod.LOGGER.warn("注册配置界面失败", e);
        }
        // 骨骼模型与动画的资源加载器：没有这两行，BedrockModelResourceSet 永远是空的，
        // 枪模一个都画不出来（这是 M6 重构客户端入口时丢掉的一行，M5 的回归点）。
        com.github.mcmodderanchor.simplebedrockmodel.v1.resource.ReloadListenersRegister.registerClient();
        // 弹孔粒子的客户端外观。
        net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(
                com.tacz.guns.init.ModParticles.BULLET_HOLE,
                (option, level, x, y, z, vx, vy, vz, random) -> new com.tacz.guns.client.particle.BulletHoleParticle(
                        level, x, y, z, option.direction(), option.pos(), level.getBlockState(option.pos())));

        // 资源重载完成后重建客户端索引：枪包的 JSON 此时已经由服务端索引解析好。
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.fromNamespaceAndPath(MOD_ID, "client_index");
            }

            @Override
            public void onResourceManagerReload(ResourceManager resourceManager) {
                // 只打标，真正的重建推到下一个客户端 tick。
                //
                // 这个监听器跑在 Minecraft.<init> 的主线程上，而它里面要做的是「解析 70 把枪、
                // 25 种弹药、128 个配件的全部显示 JSON + 199 条配方 + 重建三套索引」。
                // 之前放在这里，实测能把主线程按住十几秒：窗口已经建出来，但一帧都没画，
                // 用户看到的就是纯黑屏（连 Mojang 图标都不出现）。标题界面根本不需要这些索引，
                // 挪到 tick 里之后启动立刻可见。
                com.tacz.guns.client.model.AnimatedModelCache.clear();
                com.tacz.guns.client.sound.SoundPlayManager.clearCaches();
                indexDirty = true;
                com.tacz.guns.GunMod.LOGGER.info("客户端资源重载：已打标，索引重建推迟到下一 tick");
            }
        });

        // 断开连接 / 换世界：清掉枪口火光的开火时间戳（否则上一局刚开的火会在新世界第一帧闪一下）。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> {
                    com.tacz.guns.client.render.GunMuzzleFlash.resetTimestamps();
                    com.tacz.guns.client.render.GunShellRenderer.reset();
                    com.tacz.guns.client.gui.overlay.ClientHitFeedback.reset();
                    // 切枪追踪的缓存也清零：否则新世界里第一 tick 的 oldHotbarSelected 会停留在上一局的格子。
                    com.tacz.guns.client.gameplay.ClientInventoryTracker.reset();
                    // 时间基准也一起重置：上一局挂在异步线程上的开火/换弹任务在新世界里会因 epoch 不符而自动作废。
                    com.tacz.guns.util.time.GunTime.resetEpoch();
                });

        // HUD：手持枪械时的弹药显示。
        com.tacz.guns.client.gui.overlay.GunHudOverlay.register();
        com.tacz.guns.client.gui.overlay.GunCrosshairOverlay.register();
        com.tacz.guns.client.gui.overlay.ScopeOverlay.register();
        // 命中/击杀反馈：监听服务端广播的枪伤/击杀事件，记时间戳 + 播反馈音。
        com.tacz.guns.client.gui.overlay.ClientHitFeedback.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!com.tacz.guns.config.util.ConfigCaches.isInitialized()) {
                com.tacz.guns.config.util.ConfigCaches.init();
            }
            if (indexDirty) {
                indexDirty = false;
                rebuildIndexes(client);
            }
            // 标题界面上 SERVER_DATA 资源管理器还不存在，此时 CommonAssetsManager 必然是空的
            // （枪 0 / 弹药 0 / 配件 0），客户端索引也就建不出来，表现为「创造栏里一把枪都没有」。
            // 进入世界后集成服务端完成数据重载，这里补建一次，直到索引真的有内容为止。
            if (!indexDirty && client.player != null
                    && ClientIndexManager.getAllGuns().isEmpty()) {
                long now = System.currentTimeMillis();
                if (now - lastIndexRetry > 1000L) {
                    lastIndexRetry = now;
                    if (!com.tacz.guns.resource.CommonAssetsManager.get().getAllGuns().isEmpty()) {
                        com.tacz.guns.GunMod.LOGGER.info("进世界后补建客户端索引");
                        rebuildIndexes(client);
                    }
                }
            }
            // 动画桥必须在 tickAll 之前：本 tick 触发的动作要在本 tick 就能看到第一帧。
            if (client.player != null) {
                com.tacz.guns.client.gameplay.GunAnimationBridge.tick(client.player);
            }
            // 第一人称枪模的后坐位移每 tick 衰减一次。
            com.tacz.guns.client.render.GunFirstPersonRenderer.tick();
            com.tacz.guns.client.sound.SoundPlayManager.tickAll();
            // 先推进动画时间轴，再派发按键：这样本 tick 触发的动作在本 tick 就能看到第一帧。
            com.tacz.guns.client.model.AnimatedModelCache.tickAll();
            if (client.player == null) {
                return;
            }
            // 切枪/换物品侦测：选中格或物品变化时调用 operator.draw()，通知服务端「现在手里拿的是这把枪」。
            // 服务端没有这份 draw 状态，任何开火消息都会被判 UNKNOWN_FAIL。
            com.tacz.guns.client.gameplay.ClientInventoryTracker.tick(client.player);
            TaczKeyMappings.tick(client.player);
        });
    }

    private static void rebuildIndexes(net.minecraft.client.Minecraft client) {
        long started = System.nanoTime();
        try {
            // 原版资源自检：如果这几项是 false，说明原版资源重载本身失败，
            // 那「菜单空、没声音」就不是 tacz 造成的，日志里能一眼分清责任。
            try {
                var rm = client.getResourceManager();
                com.tacz.guns.GunMod.LOGGER.info("原版资源自检: lang={} titleBg={}",
                        rm.getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "lang/zh_cn.json")).isPresent(),
                        rm.getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "textures/gui/title/background/panorama_0.png")).isPresent());
            } catch (Throwable ignored) {
            }
            // 基岩模型/动画的索引在这里重建，而不是挂在原版重载链上（见 ReloadListenersRegister）。
            com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet
                    .getInstance().bind(client.getResourceManager());
            com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockAnimationResourceSet
                    .getInstance().bind(client.getResourceManager());
            ClientIndexManager.rebuild();
            com.tacz.guns.crafting.GunSmithTableRecipeManager.reload(client.getResourceManager());
            // 显示数据（模型/贴图/音效表）挂在索引上，必须在索引重建之后。
            com.tacz.guns.client.resource.ClientDisplayLoader.loadAll();
            com.tacz.guns.GunMod.LOGGER.info("客户端索引重建完成，耗时 {} ms",
                    (System.nanoTime() - started) / 1_000_000);
            // 模型解析本身要 6 秒左右，放到后台线程做，别让第一把手枪在渲染线程上现读 1MB JSON。
            if (!preloadStarted) {
            preloadStarted = true;
            Thread preload = new Thread(() -> {
                try {
                    com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet
                            .getInstance().preloadAll();
                } catch (Throwable t) {
                    com.tacz.guns.GunMod.LOGGER.error("模型预热失败", t);
                }
            }, "tacz-model-preload");
            preload.setDaemon(true);
            preload.start();
            }
        } catch (Throwable t) {
            // 索引失败不应该把客户端一起带走：没有枪模也还能玩，崩了就什么都玩不了。
            com.tacz.guns.GunMod.LOGGER.error("客户端索引重建失败", t);
        }
    }

    /**
     * 手持枪械且没有别的动画在播时，回到止动待机姿势。
     *
     * <p>止动待机（{@code static_idle}）是枪包里的固定姿势，不是循环动画，
     * 它的作用是把枪摆在手该在的位置——没有它，枪会停在原点。</p>
     */
    /**
     * 手持枪械且没有别的动画在播时，回到止动待机姿势。
     *
     * <p>止动待机（{@code static_idle}）是枪包里的固定姿势，不是循环动画，
     * 它的作用是把枪摆在手该在的位置——没有它，枪会停在原点。
     * 模型与动画 id 都取自枪包的 display json，每把枪各不相同。</p>
     */
    private static void playIdleIfNeeded(net.minecraft.client.player.LocalPlayer player) {
        var gun = com.tacz.guns.api.item.IGun.getIGunOrNull(player.getMainHandItem());
        if (gun == null) {
            return;
        }
        com.tacz.guns.client.resource.GunDisplayInstance display =
                com.tacz.guns.api.TimelessAPI.getGunDisplay(player.getMainHandItem()).orElse(null);
        if (display == null || display.getModel() == null) {
            return;
        }
        com.tacz.guns.client.model.AnimatedBedrockModel model =
                com.tacz.guns.client.model.AnimatedModelCache.get(display.getModel(), display.getAnimation(), display.getDefaultAnimationType());
        if (model == null) {
            return;
        }
        if (model.getCurrentAnimation() == null && model.getAnimations().containsKey("static_idle")) {
            model.play("static_idle", true);
        }
    }
}
