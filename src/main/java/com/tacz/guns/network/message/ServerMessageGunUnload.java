package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

/** 服务端告知客户端：某个玩家的枪已经卸空（用于播放卸弹动画与音效）。 */
public class ServerMessageGunUnload {
    private final int entityId;
    private final Identifier gunId;

    public ServerMessageGunUnload(int entityId, Identifier gunId) {
        this.entityId = entityId;
        this.gunId = gunId;
    }

    public static void encode(ServerMessageGunUnload message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeIdentifier(message.gunId);
    }

    public static ServerMessageGunUnload decode(FriendlyByteBuf buf) {
        return new ServerMessageGunUnload(buf.readVarInt(), buf.readIdentifier());
    }

    public static void handle(ServerMessageGunUnload message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                var level = net.minecraft.client.Minecraft.getInstance().level;
                if (level == null) {
                    return;
                }
                var entity = level.getEntity(message.entityId);
                if (entity == null) {
                    return;
                }
                com.tacz.guns.api.TimelessAPI.getGunDisplay(message.gunId, message.gunId).ifPresent(display ->
                        com.tacz.guns.client.sound.SoundPlayManager.playUnloadSound(entity, display));
            });
        }
        context.setPacketHandled(true);
    }
}
