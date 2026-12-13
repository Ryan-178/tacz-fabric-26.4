package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

/** 服务端确认合成完成：通知界面刷新材料数量与产物。 */
public class ServerMessageCraft {
    private final int menuId;

    public ServerMessageCraft(int menuId) {
        this.menuId = menuId;
    }

    public static void encode(ServerMessageCraft message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.menuId);
    }

    public static ServerMessageCraft decode(FriendlyByteBuf buf) {
        return new ServerMessageCraft(buf.readVarInt());
    }

    public static void handle(ServerMessageCraft message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                var player = net.minecraft.client.Minecraft.getInstance().player;
                if (player != null && player.containerMenu.containerId == message.menuId) {
                    // 菜单状态由服务端同步的槽位更新驱动，这里只需要重画一帧。
                    player.containerMenu.broadcastChanges();
                }
            });
        }
        context.setPacketHandled(true);
    }
}
