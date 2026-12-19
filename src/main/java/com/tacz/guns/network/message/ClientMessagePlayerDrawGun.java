package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import java.util.function.Supplier;

public class ClientMessagePlayerDrawGun {
    /** 客户端切枪/换物品时处于选中状态的快捷栏槽位（0-8）。服务端按这个槽位取物品，不依赖可能滞后的服务端选中槽同步。 */
    private final int slot;

    public ClientMessagePlayerDrawGun() {
        this(-1);
    }

    public ClientMessagePlayerDrawGun(int slot) {
        this.slot = slot;
    }

    public int getSlot() {
        return this.slot;
    }

    public static void encode(ClientMessagePlayerDrawGun message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.slot);
    }

    public static ClientMessagePlayerDrawGun decode(FriendlyByteBuf buf) {
        return new ClientMessagePlayerDrawGun(buf.readVarInt());
    }

    public static void handle(ClientMessagePlayerDrawGun message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer entity = context.getSender();
                if (entity == null) {
                    return;
                }
                Inventory inventory = entity.getInventory();
                int requested = message.getSlot();
                final int selected = (requested >= 0 && requested < inventory.getContainerSize())
                        ? requested
                        : inventory.getSelectedSlot();
                GunOperatorHooks.draw(entity, () -> inventory.getItem(selected));
            });
        }
        context.setPacketHandled(true);
    }
}
