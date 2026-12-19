package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

/** 服务端告知客户端：某个玩家手里的枪刚刚完成了卸载（播放卸弹音效）。 */
public class ServerMessageGunUnload {
    private final int entityId;
    private final Identifier gunId;
    private final Identifier gunDisplayId;

    public ServerMessageGunUnload(int entityId, Identifier gunId, Identifier gunDisplayId) {
        this.entityId = entityId;
        this.gunId = gunId;
        this.gunDisplayId = gunDisplayId;
    }

    public static void encode(ServerMessageGunUnload message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeIdentifier(message.gunId);
        buf.writeIdentifier(message.gunDisplayId);
    }

    public static ServerMessageGunUnload decode(FriendlyByteBuf buf) {
        return new ServerMessageGunUnload(buf.readVarInt(), buf.readIdentifier(), buf.readIdentifier());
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
                var display = com.tacz.guns.api.TimelessAPI
                        .getGunDisplay(message.gunDisplayId, message.gunId)
                        .orElse(null);
                if (display != null) {
                    com.tacz.guns.client.sound.SoundPlayManager.playUnloadSound(entity, display);
                }
            });
        }
        context.setPacketHandled(true);
    }
}
