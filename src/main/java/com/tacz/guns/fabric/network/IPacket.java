package com.tacz.guns.fabric.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 对应 Forge 的 {@code com.tacz.guns.network.IMessage<T>}。
 *
 * <p>只把 {@code Supplier<NetworkEvent.Context>} 换成 {@link PacketContext}，
 * encode/decode 依旧直接读写 {@link FriendlyByteBuf}，因此原有的
 * {@code writeVarInt / readUtf / writeNbt} 之类的代码可以原样保留。</p>
 */
public interface IPacket<T> {
    void encode(T message, FriendlyByteBuf buffer);

    T decode(FriendlyByteBuf buffer);

    void handle(T message, PacketContext context);
}
