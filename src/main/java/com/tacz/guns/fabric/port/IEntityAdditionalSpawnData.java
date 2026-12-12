package com.tacz.guns.fabric.port;

/**
 * Forge {@code IEntityAdditionalSpawnData} 的占位接口：实体生成时随包发送额外数据。
 *
 * <p>Fabric 上等价物是 {@code ExtendedScreenHandlerType} 之外的“实体 spawn 数据”，
 * 需要 mixin 到 {@code ClientboundAddEntityPacket}。子弹实体目前不用它（数据都走同步 key），保留空接口。</p>
 */
public interface IEntityAdditionalSpawnData {
    default void writeSpawnData(net.minecraft.network.FriendlyByteBuf buffer) {
    }

    default void readSpawnData(net.minecraft.network.FriendlyByteBuf additionalData) {
    }
}
