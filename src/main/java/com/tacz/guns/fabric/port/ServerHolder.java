package com.tacz.guns.fabric.port;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

/** 保存当前服务端实例（替代 Forge 的 {@code ServerLifecycleHooks.getCurrentServer()}）。 */
public final class ServerHolder {
    private static volatile MinecraftServer server;

    private ServerHolder() {
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> server = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> server = null);
    }

    public static MinecraftServer get() {
        return server;
    }
}
