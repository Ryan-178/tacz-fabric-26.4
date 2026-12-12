package com.tacz.guns.fabric.network;

import com.tacz.guns.client.network.ClientNetworkReceiver;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 替代 Forge {@code SimpleChannel} 的自定义信道。
 *
 * <p>Forge 的 SimpleChannel 在线上写的是「1 字节/varint 消息序号 + 消息体」，这里保持同样的线格式：
 * 一个 {@link CustomPacketPayload} 类型承载整条信道，先写消息 id，再写消息体。
 * 这样 40 多个消息类只需要把 {@code Supplier<NetworkEvent.Context>} 换成 {@link PacketContext}，
 * encode/decode 的代码一行都不用动。</p>
 */
public final class NetworkChannel {
    public enum Direction {
        PLAY_TO_SERVER,
        PLAY_TO_CLIENT
    }

    public interface Encoder<T> {
        void encode(T message, FriendlyByteBuf buffer);
    }

    public interface Decoder<T> {
        T decode(FriendlyByteBuf buffer);
    }

    public interface Handler<T> {
        void handle(T message, PacketContext context);
    }

    /** 承载单条信道里所有消息的 payload。 */
    public record ChannelPayload(CustomPacketPayload.Type<ChannelPayload> payloadType, int messageId, Object body)
            implements CustomPacketPayload {
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return this.payloadType;
        }
    }

    private static final class Binding<T> {
        private final int id;
        private final Class<T> clazz;
        private final Encoder<T> encoder;
        private final Decoder<T> decoder;
        private final Handler<T> handler;
        private final Direction direction;

        private Binding(int id, Class<T> clazz, Encoder<T> encoder, Decoder<T> decoder, Handler<T> handler, Direction direction) {
            this.id = id;
            this.clazz = clazz;
            this.encoder = encoder;
            this.decoder = decoder;
            this.handler = handler;
            this.direction = direction;
        }
    }

    private final Identifier id;
    private final Map<Integer, Binding<?>> byId = new LinkedHashMap<>();
    private final Map<Class<?>, Binding<?>> byClass = new HashMap<>();
    private CustomPacketPayload.Type<ChannelPayload> payloadType;
    private boolean sealed;

    public NetworkChannel(Identifier id) {
        this.id = id;
    }

    public Identifier getId() {
        return this.id;
    }

    /** 已注册的消息条数，给 /tacz status 用。 */
    public int getMessageCount() {
        return this.byId.size();
    }

    public <T> void registerMessage(int messageId, Class<T> clazz, Encoder<T> encoder, Decoder<T> decoder,
                                    Handler<T> handler, Direction direction) {
        if (this.sealed) {
            throw new IllegalStateException("Channel " + this.id + " is already sealed");
        }
        Binding<T> binding = new Binding<>(messageId, clazz, encoder, decoder, handler, direction);
        this.byId.put(messageId, binding);
        this.byClass.put(clazz, binding);
    }

    /**
     * 注册 payload 类型与接收端。必须在客户端/服务端两侧都执行（Mod 初始化阶段）。
     */
    public void seal() {
        if (this.sealed) {
            return;
        }
        this.sealed = true;
        this.payloadType = new CustomPacketPayload.Type<>(this.id);
        StreamCodec<RegistryFriendlyByteBuf, ChannelPayload> codec = new StreamCodec<>() {
            @Override
            public ChannelPayload decode(RegistryFriendlyByteBuf buffer) {
                int messageId = buffer.readVarInt();
                Binding<?> binding = byId.get(messageId);
                if (binding == null) {
                    throw new IllegalStateException("Unknown message id " + messageId + " on channel " + id);
                }
                return new ChannelPayload(payloadType, messageId, binding.decoder.decode(buffer));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, ChannelPayload payload) {
                Binding<?> binding = byId.get(payload.messageId());
                if (binding == null) {
                    throw new IllegalStateException("Unregistered message id " + payload.messageId());
                }
                buffer.writeVarInt(payload.messageId());
                encodeBody(binding, payload.body(), buffer);
            }
        };

        // 两个方向都要注册：同一条信道上既有 C2S 也有 S2C 消息
        PayloadTypeRegistry.serverboundPlay().register(this.payloadType, codec);
        PayloadTypeRegistry.clientboundPlay().register(this.payloadType, codec);

        ServerPlayNetworking.registerGlobalReceiver(this.payloadType, (payload, context) -> {
            Binding<?> binding = this.byId.get(payload.messageId());
            if (binding == null || binding.direction != Direction.PLAY_TO_SERVER) {
                return;
            }
            MinecraftServer server = context.player().level().getServer();
            PacketContext packetContext = new PacketContext(PacketContext.ReceptionSide.SERVER, context.player(), server);
            handleUntyped(binding, payload.body(), packetContext);
        });

        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            ClientNetworkReceiver.register(this.payloadType, this::handleClientPayload);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void encodeBody(Binding<T> binding, Object body, FriendlyByteBuf buffer) {
        binding.encoder.encode((T) body, buffer);
    }

    @SuppressWarnings("unchecked")
    private static <T> void handleUntyped(Binding<T> binding, Object body, PacketContext context) {
        binding.handler.handle((T) body, context);
    }

    private void handleClientPayload(ChannelPayload payload) {
        Binding<?> binding = this.byId.get(payload.messageId());
        if (binding == null || binding.direction != Direction.PLAY_TO_CLIENT) {
            return;
        }
        PacketContext context = new PacketContext(PacketContext.ReceptionSide.CLIENT, null, null);
        handleUntyped(binding, payload.body(), context);
    }

    // ------------------------------------------------------------------
    // 发送
    // ------------------------------------------------------------------

    public void sendToServer(Object message) {
        ClientNetworkReceiver.sendToServer(wrap(message));
    }

    public void sendToPlayer(ServerPlayer player, Object message) {
        ServerPlayNetworking.send(player, wrap(message));
    }

    public void sendToAll(MinecraftServer server, Object message) {
        ChannelPayload payload = wrap(message);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    /** 对应 Forge 的 PacketDistributor.TRACKING_ENTITY：发给同维度、能看到该实体的玩家。 */
    public void sendToTrackingEntity(Entity entity, Object message) {
        this.sendToTracking(entity, message, false);
    }

    /** 对应 Forge 的 PacketDistributor.TRACKING_ENTITY_AND_SELF。 */
    public void sendToTrackingEntityAndSelf(Entity entity, Object message) {
        this.sendToTracking(entity, message, true);
    }

    /** 对应 Forge 的 PacketDistributor.DIMENSION。 */
    public void sendToDimension(Level level, Object message) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ChannelPayload payload = wrap(message);
        for (ServerPlayer player : serverLevel.players()) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    private void sendToTracking(Entity entity, Object message, boolean includeSelf) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        ChannelPayload payload = wrap(message);
        double range = 128.0D;
        double rangeSq = range * range;
        for (ServerPlayer player : level.players()) {
            if (!includeSelf && player == entity) {
                continue;
            }
            if (player.distanceToSqr(entity) <= rangeSq) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    /**
     * 对应 Forge 的 {@code SimpleChannel#reply}：向“发来这个包的那一端”回一条消息。
     * 服务端收到 C2S 包时回给该玩家；客户端收到 S2C 包时回给服务端。
     */
    public void reply(Object message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            ServerPlayer sender = context.getSender();
            if (sender != null) {
                sendToPlayer(sender, message);
            }
            return;
        }
        sendToServer(message);
    }

    private ChannelPayload wrap(@Nullable Object message) {
        if (message == null) {
            throw new IllegalArgumentException("Message must not be null");
        }
        Binding<?> binding = this.byClass.get(message.getClass());
        if (binding == null) {
            throw new IllegalArgumentException("Unregistered message type " + message.getClass().getName());
        }
        return new ChannelPayload(this.payloadType, binding.id, message);
    }
}
