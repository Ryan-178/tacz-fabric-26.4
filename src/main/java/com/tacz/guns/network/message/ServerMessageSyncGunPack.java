package com.tacz.guns.network.message;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.resource.network.DataType;
import com.tacz.guns.resource.network.GunPackSync;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * 枪包同步：服务端把自己加载出来的数据打包成压缩分片发给客户端。
 *
 * <p>默认枪包打进 jar 时两端数据一致，这套机制看起来是多余的；但它保证了
 * <b>服务端装了额外枪包时客户端也能看到</b>（服主往 {@code config/tacz/} 放一个枪包，
 * 玩家不用自己装）。所以这里保留完整实现，而不是降级成握手。</p>
 *
 * <p>协议：服务端把所有类型的数据序列化成一段 JSON map，GZIP 压缩后按 256KB 切片；
 * 收到第 0 片时重置接收器，收齐最后一片才解压反序列化。TCP 保证顺序，所以不需要乱序重排。</p>
 */
public class ServerMessageSyncGunPack {
    private static final GunPackSync.Receiver RECEIVER = new GunPackSync.Receiver();

    private final GunPackSync.Part part;

    public ServerMessageSyncGunPack(GunPackSync.Part part) {
        this.part = part;
    }

    /** 资源重载后调用一次，所有玩家复用同一组压缩分片。 */
    public static List<ServerMessageSyncGunPack> createMessages(Map<DataType, Map<Identifier, String>> cache) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(256, GunPackSync.MAX_SYNC_SIZE));
        try {
            // 手写 map：26.4 的 writeMap 签名变了，这里按 size + 循环编码。
            buf.writeVarInt(cache.size());
            for (Map.Entry<DataType, Map<Identifier, String>> outer : cache.entrySet()) {
                buf.writeEnum(outer.getKey());
                buf.writeVarInt(outer.getValue().size());
                for (Map.Entry<Identifier, String> inner : outer.getValue().entrySet()) {
                    buf.writeIdentifier(inner.getKey());
                    buf.writeUtf(inner.getValue(), GunPackSync.MAX_SYNC_SIZE);
                }
            }
            byte[] uncompressed = new byte[buf.readableBytes()];
            buf.readBytes(uncompressed);
            List<GunPackSync.Part> parts = GunPackSync.compressAndSplit(uncompressed);
            GunMod.LOGGER.info("枪包同步：{} 字节 -> 压缩 {} 字节，{} 片",
                    uncompressed.length, parts.getFirst().compressedSize(), parts.size());
            return parts.stream().map(ServerMessageSyncGunPack::new).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("准备枪包同步失败", e);
        } finally {
            buf.release();
        }
    }

    public static void encode(ServerMessageSyncGunPack message, FriendlyByteBuf buf) {
        GunPackSync.Part part = message.part;
        buf.writeUUID(part.transferId());
        buf.writeVarInt(part.index());
        buf.writeVarInt(part.compressedSize());
        buf.writeVarInt(part.uncompressedSize());
        buf.writeByteArray(part.data());
    }

    public static ServerMessageSyncGunPack decode(FriendlyByteBuf buf) {
        return new ServerMessageSyncGunPack(new GunPackSync.Part(buf.readUUID(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readByteArray(GunPackSync.CHUNK_SIZE)));
    }

    public static void handle(ServerMessageSyncGunPack message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> {
                try {
                    byte[] complete = RECEIVER.accept(message.part);
                    if (complete != null) {
                        apply(complete);
                    }
                } catch (IOException | RuntimeException e) {
                    GunMod.LOGGER.warn("枪包同步分片处理失败", e);
                    RECEIVER.clear();
                }
            });
        }
        context.setPacketHandled(true);
    }

    /** 一整包收齐后：反序列化 -> 灌进网络缓存 -> 重建客户端索引。 */
    private static void apply(byte[] payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload));
        try {
            Map<DataType, Map<Identifier, String>> cache = new java.util.EnumMap<>(DataType.class);
            int typeCount = buf.readVarInt();
            for (int i = 0; i < typeCount; i++) {
                DataType type = buf.readEnum(DataType.class);
                int size = buf.readVarInt();
                Map<Identifier, String> entries = new java.util.HashMap<>(size);
                for (int j = 0; j < size; j++) {
                    entries.put(buf.readIdentifier(), buf.readUtf(GunPackSync.MAX_SYNC_SIZE));
                }
                cache.put(type, entries);
            }
            com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.fromNetwork(cache);
            com.tacz.guns.client.resource.index.ClientIndexManager.rebuild();
            com.tacz.guns.client.resource.ClientDisplayLoader.loadAll();
            int guns = cache.getOrDefault(DataType.GUN_INDEX, Map.of()).size();
            GunMod.LOGGER.info("枪包同步完成：{} 类数据，{} 把枪", cache.size(), guns);
        } finally {
            buf.release();
        }
    }

    /** 断线或切换服务器时清掉半截的接收状态。 */
    public static void clearPendingSync() {
        RECEIVER.clear();
    }
}
