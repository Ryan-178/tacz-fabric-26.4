package com.tacz.guns.client.network;

import com.tacz.guns.fabric.network.NetworkChannel.ChannelPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.function.Consumer;

/**
 * 客户端侧的网络注册与发包入口。
 *
 * <p>单独放在 client 包里是有意的：专用服务端没有客户端类，如果把这些调用写在 common 代码里，
 * 服务端加载类时会直接崩。因此 {@code NetworkChannel} 只在检测到客户端环境时才引用本类。</p>
 */
public final class ClientNetworkReceiver {
    private ClientNetworkReceiver() {
    }

    /** 由 {@code NetworkChannel#seal()} 在客户端环境调用。 */
    public static void register(CustomPacketPayload.Type<ChannelPayload> type, Consumer<ChannelPayload> dispatcher) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> dispatcher.accept(payload));
    }

    public static void sendToServer(ChannelPayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
