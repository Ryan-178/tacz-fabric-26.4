package com.tacz.guns.network.message.event;

import com.tacz.guns.fabric.event.TaczEventBus;
import com.tacz.guns.fabric.event.LogicalSide;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.network.BufHelper;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.function.Supplier;

public class ServerMessageGunFirePost {
    private final int shooterId;
    private final ItemStack gunItemStack;

    public ServerMessageGunFirePost(int shooterId, ItemStack gunItemStack) {
        this.shooterId = shooterId;
        this.gunItemStack = gunItemStack;
    }

    public static void encode(ServerMessageGunFirePost message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.shooterId);
        BufHelper.writeItemStack(buf, message.gunItemStack);
    }

    public static ServerMessageGunFirePost decode(FriendlyByteBuf buf) {
        int shooterId = buf.readVarInt();
        ItemStack gunItemStack = BufHelper.readItemStack(buf);
        return new ServerMessageGunFirePost(shooterId, gunItemStack);
    }

    public static void handle(ServerMessageGunFirePost message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> doClientEvent(message));
        }
        context.setPacketHandled(true);
    }

    private static void doClientEvent(ServerMessageGunFirePost message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (level.getEntity(message.shooterId) instanceof LivingEntity shooter) {
            // 枪口火光：按射手实体记时间戳，第三人称渲染时 50ms 内跟着 muzzle_flash 骨骼画。
            com.tacz.guns.client.render.GunMuzzleFlash.onEntityShoot(shooter);
            TaczEventBus.post(new GunFirePostEvent(shooter, message.gunItemStack, LogicalSide.CLIENT));
        }
    }
}
