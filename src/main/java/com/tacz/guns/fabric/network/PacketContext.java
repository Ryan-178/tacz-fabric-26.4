package com.tacz.guns.fabric.network;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;

/**
 * 对应 Forge 的 {@code NetworkEvent.Context}。
 *
 * <p>Fabric 的 {@code ServerPlayNetworking} 回调已经在服务端主线程执行，客户端回调同样在主线程，
 * 所以 {@link #enqueueWork(Runnable)} 直接执行即可（保留该方法是为了让移植过来的消息类少改代码）。</p>
 */
public final class PacketContext {
    public enum ReceptionSide {
        CLIENT,
        SERVER
    }

    private final ReceptionSide side;
    @Nullable
    private final ServerPlayer sender;
    @Nullable
    private final MinecraftServer server;

    PacketContext(ReceptionSide side, @Nullable ServerPlayer sender, @Nullable MinecraftServer server) {
        this.side = side;
        this.sender = sender;
        this.server = server;
    }

    /** 收到包的一侧。注意不是发包方向：C2S 包在服务端收到时是 SERVER。 */
    public ReceptionSide getReceptionSide() {
        return this.side;
    }

    @Nullable
    public ServerPlayer getSender() {
        return this.sender;
    }

    @Nullable
    public MinecraftServer getServer() {
        return this.server;
    }

    /** Fabric 已在主线程回调，这里同步执行，语义与 Forge 的 enqueueWork 等价。 */
    public void enqueueWork(Runnable runnable) {
        runnable.run();
    }

    /** Forge 里用于标记“已处理”，Fabric 无需该标记，保留空实现以减小移植 diff。 */
    public void setPacketHandled(boolean handled) {
        // no-op
    }
}
