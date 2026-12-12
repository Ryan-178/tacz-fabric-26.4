package com.tacz.guns.client;

import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.ReloadListenersRegister;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 客户端入口。
 *
 * <p>目前只做两件事：挂 bedrock 模型/动画的资源重载监听器。
 * 方块实体与物品渲染器通过 mixin 注入 26.4 的客户端注册表（见 {@code MixinBlockEntityRenderers}）。</p>
 */
@Environment(EnvType.CLIENT)
public class TaczClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ReloadListenersRegister.registerClient();
    }
}
