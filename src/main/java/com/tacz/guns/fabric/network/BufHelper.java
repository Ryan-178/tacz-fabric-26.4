package com.tacz.guns.fabric.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * 26.4 的 {@code FriendlyByteBuf} 已经没有 {@code writeItem/readItem}：
 * 物品要经过注册表感知的 {@code StreamCodec}。
 *
 * <p>线上实际传入的永远是 {@link RegistryFriendlyByteBuf}（play 阶段的信道类型），
 * 这里做一次窄化转换，让各个消息类仍然只持有 {@code FriendlyByteBuf} 参数。</p>
 */
public final class BufHelper {
    public static void writeItemStack(FriendlyByteBuf buf, ItemStack stack) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(asRegistry(buf), stack);
    }

    public static ItemStack readItemStack(FriendlyByteBuf buf) {
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(asRegistry(buf));
    }

    public static RegistryFriendlyByteBuf asRegistry(FriendlyByteBuf buf) {
        if (buf instanceof RegistryFriendlyByteBuf registryBuf) {
            return registryBuf;
        }
        throw new IllegalStateException("Expected RegistryFriendlyByteBuf but got " + buf.getClass().getName()
                + "（该消息只允许注册在 play 阶段信道上）");
    }

    private BufHelper() {
    }
}
