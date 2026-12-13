package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** 客户端请求「卸下整把枪的弹药」。服务端校验手牌与枪 id 后执行。 */
public class ClientMessagePlayerUnloadGun {
    private final int slot;
    private final Identifier gunId;

    public ClientMessagePlayerUnloadGun(int slot, Identifier gunId) {
        this.slot = slot;
        this.gunId = gunId;
    }

    public static void encode(ClientMessagePlayerUnloadGun message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.slot);
        buf.writeIdentifier(message.gunId);
    }

    public static ClientMessagePlayerUnloadGun decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerUnloadGun(buf.readVarInt(), buf.readIdentifier());
    }

    public static void handle(ClientMessagePlayerUnloadGun message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) {
                    return;
                }
                if (!player.isAlive() || player.isSpectator()
                        || message.slot < 0 || message.slot >= 9
                        || player.getInventory().getSelectedSlot() != message.slot) {
                    fail(player);
                    return;
                }
                ItemStack stack = player.getMainHandItem();
                IGun gun = IGun.getIGunOrNull(stack);
                if (gun == null || !message.gunId.equals(gun.getGunId(stack))) {
                    fail(player);
                    return;
                }
                if (!gun.hasBulletInBarrel(stack) && gun.getCurrentAmmoCount(stack) <= 0) {
                    fail(player);
                    return;
                }
                // 把弹匣里的子弹退回背包（IGun 里已有通用实现）。
                gun.dropAllAmmo(player, stack);
                player.inventoryMenu.broadcastChanges();
                com.tacz.guns.network.NetworkHandler.sendToClientPlayer(
                        new ServerMessageGunUnload(player.getId(), message.gunId), player);
            });
        }
        context.setPacketHandled(true);
    }

    private static void fail(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.tacz.unload.fail"), true);
    }
}
