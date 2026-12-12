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
        // 资源重载完成后重建客户端索引：枪包的 JSON 此时已经由服务端索引解析好。
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.fromNamespaceAndPath(MOD_ID, "client_index");
            }

            @Override
            public void onResourceManagerReload(ResourceManager resourceManager) {
                ClientIndexManager.rebuild();
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) {
                TaczKeyMappings.tick(client.player);
            }
        });
    }
}
