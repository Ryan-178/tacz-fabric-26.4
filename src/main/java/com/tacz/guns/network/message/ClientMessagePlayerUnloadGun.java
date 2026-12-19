package com.tacz.guns.network.message;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端请求「卸下整把枪的弹药」。服务端校验手牌与枪 id 后走和上游一致的
 * {@link IGunOperator#unloadAmmo()} 链路（经 LivingEntityUnload → GunAmmoUnloadHelper 退弹）。
 */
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
                var index = TimelessAPI.getCommonGunIndex(message.gunId).orElse(null);
                if (index == null) {
                    fail(player);
                    return;
                }
                if (!index.canUnloadAmmo() || gun.useInventoryAmmo(stack)) {
                    player.sendSystemMessage(Component.translatable("message.tacz.unload.unsupported"), true);
                    return;
                }
                Bolt bolt = index.getGunData().getBolt();
                long ammoBefore = getLoadedAmmoCount(gun, stack, bolt);
                if (ammoBefore == 0) {
                    player.sendSystemMessage(Component.translatable("message.tacz.unload.no_ammo"), true);
                    return;
                }
                Identifier gunDisplayId = gun.getGunDisplayId(stack);
                IGunOperator.fromLivingEntity(player).unloadAmmo();
                player.inventoryMenu.broadcastChanges();
                if (getLoadedAmmoCount(gun, stack, bolt) < ammoBefore) {
                    com.tacz.guns.network.NetworkHandler.sendToClientPlayer(
                            new ServerMessageGunUnload(player.getId(), message.gunId, gunDisplayId), player);
                } else {
                    fail(player);
                }
            });
        }
        context.setPacketHandled(true);
    }

    private static long getLoadedAmmoCount(IGun gun, ItemStack stack, Bolt bolt) {
        return Math.max(0L, gun.getCurrentAmmoCount(stack))
                + (bolt != Bolt.OPEN_BOLT && gun.hasBulletInBarrel(stack) ? 1L : 0L);
    }

    private static void fail(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.tacz.unload.fail"), true);
    }
}
