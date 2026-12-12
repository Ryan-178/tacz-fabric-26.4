package com.tacz.guns.network.message;

import com.tacz.guns.entity.sync.core.DataEntry;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * 移植自 1.20.1 的 {@code com.tacz.guns.network.message.ServerMessageUpdateEntityData}。
 *
 * <p>这是 {@code entity/sync} 同步框架的“下行通道”：服务端把 {@link DataEntry} 变更打成一个包，
 * 客户端收到后直接写回 {@link SyncedEntityData}（也就是本地实体身上的同名数据）。</p>
 *
 * <p>线格式与 1.20.1 完全一致：{@code varint 实体 id + varint 条目数 + 逐条 DataEntry}，
 * 其中 {@code DataEntry} 内部是 {@code varint 数据 key id + 序列化后的值}（见 {@code DataEntry#write}）。</p>
 */
public class ServerMessageUpdateEntityData {
    private final int entityId;
    private final List<DataEntry<?, ?>> entries;

    public ServerMessageUpdateEntityData(int entityId, List<DataEntry<?, ?>> entries) {
        this.entityId = entityId;
        this.entries = entries;
    }

    public static void encode(ServerMessageUpdateEntityData message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeVarInt(message.entries.size());
        message.entries.forEach(entry -> entry.write(buf));
    }

    public static ServerMessageUpdateEntityData decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        int size = buf.readVarInt();
        List<DataEntry<?, ?>> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(DataEntry.read(buf));
        }
        return new ServerMessageUpdateEntityData(entityId, entries);
    }

    public static void handle(ServerMessageUpdateEntityData message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> onHandle(message));
        }
        context.setPacketHandled(true);
    }

    /** 只在客户端执行：交给 client 包处理（common 侧不能出现任何客户端 MC 类型）。 */
    private static void onHandle(ServerMessageUpdateEntityData message) {
        com.tacz.guns.client.network.ClientEntityDataHandler.onUpdateEntityData(message.entityId, message.entries);
    }

    public int getEntityId() {
        return this.entityId;
    }

    public List<DataEntry<?, ?>> getEntries() {
        return this.entries;
    }
}
