package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端通知客户端：枪的配件变了，改装界面该重画。
 *
 * <p>26.4 去掉了 {@code Minecraft.screen} 字段，这里不直接去摸当前屏幕，改为
 * 让客户端在下一帧自行读取 {@code containerMenu} 同步下来的槽位并重画；
 * 载入答案从 {@link com.tacz.guns.client.gui.GunRefitScreen#requestRefresh()} 取。</p>
 */
public class ServerMessageRefreshRefitScreen {

    public ServerMessageRefreshRefitScreen() {
    }

    public static void encode(ServerMessageRefreshRefitScreen message, FriendlyByteBuf buf) {
        // 无负载
    }

    public static ServerMessageRefreshRefitScreen decode(FriendlyByteBuf buf) {
        return new ServerMessageRefreshRefitScreen();
    }

    public static void handle(ServerMessageRefreshRefitScreen message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(com.tacz.guns.client.gui.GunRefitScreen::requestRefresh);
        }
        context.setPacketHandled(true);
    }
}
