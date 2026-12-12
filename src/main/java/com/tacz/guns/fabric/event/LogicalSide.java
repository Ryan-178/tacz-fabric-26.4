package com.tacz.guns.fabric.event;

/**
 * 替代 Forge 的 {@code net.minecraftforge.fml.LogicalSide}。
 *
 * <p>注意它表达的是“逻辑侧”（客户端逻辑 / 服务端逻辑），不是物理环境：
 * 单人游戏里逻辑服务端跑在客户端进程内，这一点和 {@code EnvType} 不一样。</p>
 */
public enum LogicalSide {
    CLIENT,
    SERVER;

    public boolean isClient() {
        return this == CLIENT;
    }

    public boolean isServer() {
        return this == SERVER;
    }
}
