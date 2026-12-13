package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 服务端通知客户端：主手与副手刚刚交换过。
 *
 * <p>1.20.1 里它是为了让客户端在「F 换手」后重置枪械状态（瞄准、换弹计时等）；
 * 26.4 的枪械状态机已经按主手物品变化自行重置，这里保留消息以维持协议一致。</p>
 */
public class ServerMessageSwapItem {

    public ServerMessageSwapItem() {
    }

    public static void encode(ServerMessageSwapItem message, FriendlyByteBuf buf) {
        // 无负载
    }

    public static ServerMessageSwapItem decode(FriendlyByteBuf buf) {
        return new ServerMessageSwapItem();
    }

    public static void handle(ServerMessageSwapItem message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                var player = net.minecraft.client.Minecraft.getInstance().player;
                if (player != null) {
                    player.resetAttackStrengthTicker();
                }
            });
        }
        context.setPacketHandled(true);
    }
}
