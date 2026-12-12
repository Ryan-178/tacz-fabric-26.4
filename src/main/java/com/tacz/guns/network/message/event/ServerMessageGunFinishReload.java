package com.tacz.guns.network.message.event;

import com.tacz.guns.fabric.event.TaczEventBus;
import com.tacz.guns.fabric.event.LogicalSide;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.network.BufHelper;
import com.tacz.guns.api.event.common.GunFinishReloadEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.function.Supplier;

public class ServerMessageGunFinishReload {
    private final int shooterId;
    private final ItemStack gunItemStack;

    public ServerMessageGunFinishReload(int shooterId, ItemStack gunItemStack) {
        this.shooterId = shooterId;
        this.gunItemStack = gunItemStack;
    }

    public static void encode(ServerMessageGunFinishReload message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.shooterId);
        BufHelper.writeItemStack(buf, message.gunItemStack);
    }

    public static ServerMessageGunFinishReload decode(FriendlyByteBuf buf) {
        int shooterId = buf.readVarInt();
        ItemStack gunItemStack = BufHelper.readItemStack(buf);
        return new ServerMessageGunFinishReload(shooterId, gunItemStack);
    }

    public static void handle(ServerMessageGunFinishReload message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> doClientEvent(message));
        }
        context.setPacketHandled(true);
    }

    private static void doClientEvent(ServerMessageGunFinishReload message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (level.getEntity(message.shooterId) instanceof LivingEntity shooter) {
            TaczEventBus.post(new GunFinishReloadEvent(shooter, message.gunItemStack, LogicalSide.CLIENT));
        }
    }
}
