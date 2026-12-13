package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.inventory.AmmoStorageEntry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端把弹药箱的聚合内容同步给客户端。
 *
 * <p>弹药箱存的不是格子而是「弹药类型 → 数量」，原版槽位同步表达不了，所以单独发这条消息。</p>
 */
public record ServerMessageAmmoStorageContents(int containerId, int capacityStacks, long usedStacks,
                                               List<AmmoStorageEntry> entries) {
    public ServerMessageAmmoStorageContents {
        entries = List.copyOf(entries);
    }

    public static void encode(ServerMessageAmmoStorageContents message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeVarInt(message.capacityStacks);
        buf.writeVarLong(message.usedStacks);
        buf.writeVarInt(message.entries.size());
        for (AmmoStorageEntry entry : message.entries) {
            buf.writeVarInt(entry.id());
            buf.writeNbt(com.tacz.guns.util.ItemStackNbt.save(entry.sample()));
            buf.writeVarLong(entry.count());
            buf.writeVarLong(entry.remainingCapacity());
        }
    }

    public static ServerMessageAmmoStorageContents decode(FriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        int capacityStacks = buf.readVarInt();
        long usedStacks = buf.readVarLong();
        int size = buf.readVarInt();
        List<AmmoStorageEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            int id = buf.readVarInt();
            var sampleTag = buf.readNbt();
            ItemStack sample = sampleTag == null ? ItemStack.EMPTY : com.tacz.guns.util.ItemStackNbt.load(sampleTag);
            long count = buf.readVarLong();
            long remaining = buf.readVarLong();
            entries.add(new AmmoStorageEntry(id, sample, count, remaining));
        }
        return new ServerMessageAmmoStorageContents(containerId, capacityStacks, usedStacks, entries);
    }

    public static void handle(ServerMessageAmmoStorageContents message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                var player = net.minecraft.client.Minecraft.getInstance().player;
                if (player != null && player.containerMenu.containerId == message.containerId
                        && player.containerMenu instanceof com.tacz.guns.inventory.AmmoStorageMenu menu) {
                    menu.applyServerContents(message.entries());
                }
            });
        }
        context.setPacketHandled(true);
    }
}
