package com.tacz.guns.particles;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * 弹孔粒子参数（方向 + 命中的方块坐标）。
 * 1.20.1 还携带 ammo/gun/display id 用来取染色与开关，26.4 端口把这几项简化为纯弹孔贴花。
 */
public record BulletHoleOption(ParticleType<BulletHoleOption> type, Direction direction, BlockPos pos)
        implements ParticleOptions {

    public static MapCodec<BulletHoleOption> codec(ParticleType<BulletHoleOption> type) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Direction.CODEC.fieldOf("direction").forGetter(BulletHoleOption::direction),
                BlockPos.CODEC.fieldOf("pos").forGetter(BulletHoleOption::pos)
        ).apply(instance, (direction, pos) -> new BulletHoleOption(type, direction, pos)));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, BulletHoleOption> streamCodec(ParticleType<BulletHoleOption> type) {
        return StreamCodec.of((buf, option) -> {
            buf.writeEnum(option.direction());
            buf.writeBlockPos(option.pos());
        }, buf -> new BulletHoleOption(type, buf.readEnum(Direction.class), buf.readBlockPos()));
    }

    @Override
    public ParticleType<BulletHoleOption> getType() {
        return type;
    }
}
