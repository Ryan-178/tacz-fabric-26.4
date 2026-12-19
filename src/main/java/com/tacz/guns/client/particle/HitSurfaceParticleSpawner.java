package com.tacz.guns.client.particle;

import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * 命中方块表面的溅射粒子：按命中面法线喷出方块碎屑，燃烧弹改成火星与烟。
 */
public final class HitSurfaceParticleSpawner {
    private HitSurfaceParticleSpawner() {
    }

    public static void spawn(ClientLevel level, Vec3 hitPos, Direction direction, BlockPos blockPos, boolean incendiary) {
        if (!RenderConfig.HIT_PARTICLE_ENABLE.get()) {
            return;
        }
        int maxDistance = RenderConfig.HIT_PARTICLE_MAX_DISTANCE.get();
        if (maxDistance > 0) {
            var player = Minecraft.getInstance().player;
            if (player == null || player.distanceToSqr(hitPos) > (double) maxDistance * maxDistance) {
                return;
            }
        }
        BlockState state = level.getBlockState(blockPos);
        double nx = direction.getStepX();
        double ny = direction.getStepY();
        double nz = direction.getStepZ();
        int count = incendiary ? 5 : 4;
        for (int i = 0; i < count; i++) {
            double spread = 0.12D;
            double vx = nx * 0.16D + (level.getRandom().nextDouble() - 0.5D) * spread;
            double vy = ny * 0.16D + level.getRandom().nextDouble() * 0.12D;
            double vz = nz * 0.16D + (level.getRandom().nextDouble() - 0.5D) * spread;
            if (incendiary) {
                level.addParticle(ParticleTypes.FLAME, hitPos.x, hitPos.y, hitPos.z, vx, vy, vz);
            } else {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        hitPos.x, hitPos.y, hitPos.z, vx, vy, vz);
            }
        }
    }
}
