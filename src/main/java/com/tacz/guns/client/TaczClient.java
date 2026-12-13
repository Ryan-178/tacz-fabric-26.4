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

    @Override
    public void onInitializeClient() {
        // 按键必须在这里注册：Fabric 要求早于 GameOptions 初始化。
        TaczKeyMappings.register();
        // 骨骼模型与动画的资源加载器：没有这两行，BedrockModelResourceSet 永远是空的，
        // 枪模一个都画不出来（这是 M6 重构客户端入口时丢掉的一行，M5 的回归点）。
        com.github.mcmodderanchor.simplebedrockmodel.v1.resource.ReloadListenersRegister.registerClient();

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
                indexDirty = true;
                com.tacz.guns.GunMod.LOGGER.info("客户端资源重载：已打标，索引重建推迟到下一 tick");
            }
        });

        // HUD：手持枪械时的弹药显示。
        com.tacz.guns.client.gui.overlay.GunHudOverlay.register();
        com.tacz.guns.client.gui.overlay.GunCrosshairOverlay.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (indexDirty) {
                indexDirty = false;
                rebuildIndexes(client);
            }
            // 第一人称枪模的后坐位移每 tick 衰减一次。
            com.tacz.guns.client.render.GunFirstPersonRenderer.tick();
            // 先推进动画时间轴，再派发按键：这样本 tick 触发的动作在本 tick 就能看到第一帧。
            com.tacz.guns.client.model.AnimatedModelCache.tickAll();
            if (client.player == null) {
                return;
            }
            TaczKeyMappings.tick(client.player);
            playIdleIfNeeded(client.player);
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
                com.tacz.guns.client.model.AnimatedModelCache.get(display.getModel());
        if (model == null) {
            return;
        }
        if (model.getCurrentAnimation() == null && model.getAnimations().containsKey("static_idle")) {
            model.play("static_idle", true);
        }
    }
}
