package com.github.mcmodderanchor.simplebedrockmodel.v1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * 26.4 / Fabric：客户端初始化入口，由 TACZ 的 {@code TaczClient} 在 {@code ClientModInitializer} 里调用。
 */
@Environment(EnvType.CLIENT)
public final class ClientSetupEvent {
    private ClientSetupEvent() {
    }

    public static void onClientSetup() {
    }
}
