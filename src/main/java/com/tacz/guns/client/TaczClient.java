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

    @Override
    public void onInitializeClient() {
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
                // 模型实例持有已烘焙的骨骼树，重载后必须丢弃，否则会继续用旧资源。
                com.tacz.guns.client.model.AnimatedModelCache.clear();
                ClientIndexManager.rebuild();
                com.tacz.guns.crafting.GunSmithTableRecipeManager.reload(resourceManager);
                // 显示数据（模型/贴图/音效表）挂在索引上，必须在索引重建之后。
                com.tacz.guns.client.resource.ClientDisplayLoader.loadAll();
            }
        });

        // HUD：手持枪械时的弹药显示。
        com.tacz.guns.client.gui.overlay.GunHudOverlay.register();
        com.tacz.guns.client.gui.overlay.GunCrosshairOverlay.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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

    /**
     * 手持枪械且没有别的动画在播时，回到止动待机姿势。
     *
     * <p>止动待机（{@code static_idle}）是枪包里的固定姿势，不是循环动画，
     * 它的作用是把枪摆在手该在的位置——没有它，枪会停在原点。</p>
     */
    /** 手持枪械的默认模型：枪械物品在 items json 里统一声明成 ak47 的模型。 */
    private static net.minecraft.resources.Identifier playIdleFallback() {
        // 模型 id，不是动画 id：枪包里的模型文件在 geo_models/gun/ 下，带 _geo 后缀。
        return net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "gun/ak47_geo");
    }

    private static void playIdleIfNeeded(net.minecraft.client.player.LocalPlayer player) {
        var gun = com.tacz.guns.api.item.IGun.getIGunOrNull(player.getMainHandItem());
        if (gun == null) {
            return;
        }
        net.minecraft.resources.Identifier modelId = com.tacz.guns.client.render.BedrockModelIds.of(player.getMainHandItem(), playIdleFallback(), true);
        if (modelId == null) {
            return;
        }
        com.tacz.guns.client.model.AnimatedBedrockModel model = com.tacz.guns.client.model.AnimatedModelCache.get(modelId);
        if (model == null || model.getCurrentAnimation() != null) {
            return;
        }
        model.play("static_idle", false);
    }
}
