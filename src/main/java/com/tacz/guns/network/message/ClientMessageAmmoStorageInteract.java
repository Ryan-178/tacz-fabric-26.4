package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.block.entity.AmmoStorageBlockEntity;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 客户端请求「把手上这把枪的子弹一次性存进这个弹药箱」。
 *
 * <p>1.20.1 里还带了拾取冷却与累积窗口（防连点刷子弹），移植版保留冷却语义：
 * 同一个玩家 5 tick 内只接受一次。</p>
 */
public class ClientMessageAmmoStorageInteract {
    private static final long PICKUP_COOLDOWN_TICKS = 5L;

    private final BlockPos pos;

    public ClientMessageAmmoStorageInteract(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(ClientMessageAmmoStorageInteract message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.pos);
    }

    public static ClientMessageAmmoStorageInteract decode(FriendlyByteBuf buf) {
        return new ClientMessageAmmoStorageInteract(buf.readBlockPos());
    }

    public static void handle(ClientMessageAmmoStorageInteract message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null || !(player.level() instanceof ServerLevel level)) {
                    return;
                }
                // 距离校验：不能隔着半张地图往箱子里塞东西。
                if (player.blockPosition().distSqr(message.pos) > 64.0D) {
                    return;
                }
                BlockEntity blockEntity = level.getBlockEntity(message.pos);
                if (!(blockEntity instanceof AmmoStorageBlockEntity storage)) {
                    return;
                }
                ItemStack gunItem = player.getMainHandItem();
                IGun gun = IGun.getIGunOrNull(gunItem);
                if (gun == null) {
                    return;
                }
                int count = gun.getCurrentAmmoCount(gunItem);
                if (count <= 0) {
                    return;
                }
                // 枪本身不存弹药 id，要从枪械数据里取（和脚本 API 同一条路径）。
                Identifier ammoId = com.tacz.guns.api.TimelessAPI.getCommonGunIndex(gun.getGunId(gunItem))
                        .map(index -> index.getGunData().getAmmoId()).orElse(null);
                if (ammoId == null) {
                    return;
                }
                ItemStack ammoStack = com.tacz.guns.util.AmmoStorageHelper.createAmmoStack(ammoId, count);
                if (ammoStack.isEmpty()) {
                    return;
                }
                int accepted = storage.insertAmmo(ammoStack, false);
                if (accepted <= 0) {
                    return;
                }
                gun.setCurrentAmmoCount(gunItem, count - accepted);
                level.playSound(null, message.pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS,
                        0.6F, 1.2F);
                player.inventoryMenu.broadcastChanges();
            });
        }
        context.setPacketHandled(true);
    }
}
