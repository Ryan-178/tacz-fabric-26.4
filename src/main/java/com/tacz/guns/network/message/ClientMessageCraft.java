package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.inventory.GunSmithTableMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** 客户端请求在工作台造一件东西：只发配方 id 与菜单 id，材料与产物都在服务端处理。 */
public class ClientMessageCraft {
    private final Identifier recipeId;
    private final int menuId;

    public ClientMessageCraft(Identifier recipeId, int menuId) {
        this.recipeId = recipeId;
        this.menuId = menuId;
    }

    public static void encode(ClientMessageCraft message, FriendlyByteBuf buf) {
        buf.writeIdentifier(message.recipeId);
        buf.writeVarInt(message.menuId);
    }

    public static ClientMessageCraft decode(FriendlyByteBuf buf) {
        return new ClientMessageCraft(buf.readIdentifier(), buf.readVarInt());
    }

    public static void handle(ClientMessageCraft message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                if (player.containerMenu.containerId == message.menuId
                        && player.containerMenu instanceof GunSmithTableMenu menu) {
                    menu.doCraft(message.recipeId, player);
                }
            });
        }
        context.setPacketHandled(true);
    }
}
