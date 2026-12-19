package com.tacz.guns.client.particle;

import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.init.ModParticles;
import com.tacz.guns.particles.BulletHoleOption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端处理子弹命中方块：溅射粒子 + 方块被击中的声音 + 贴面弹孔。
 * 对应上游 {@code HitBlockEffectHandler}。
 */
public final class HitBlockEffectHandler {
    private static final double MAX_SOUND_DISTANCE_SQR = 64.0D * 64.0D;
    private static final Map<SoundEvent, SoundLimit> SOUND_LIMIT = new HashMap<>();

    private HitBlockEffectHandler() {
    }

    public static void handle(ClientLevel level, Vec3 hitPos, Direction direction, BlockPos blockPos,
                              String ammoId, String gunId, String gunDisplayId, boolean incendiary) {
        BlockState state = level.getBlockState(blockPos);
        if (state.isAir() || state.is(ModBlocks.TARGET.get()) || !attaches(level, blockPos, hitPos)) {
            return;
        }
        HitSurfaceParticleSpawner.spawn(level, hitPos, direction, blockPos, incendiary);
        playStepSound(level, state, hitPos);
        Vec3 decalPos = hitPos.add(direction.getStepX() * 0.004D,
                direction.getStepY() * 0.004D, direction.getStepZ() * 0.004D);
        level.addParticle(new BulletHoleOption(ModParticles.BULLET_HOLE, direction, blockPos),
                decalPos.x, decalPos.y, decalPos.z, 0.0D, 0.0D, 0.0D);
    }

    private static boolean attaches(ClientLevel level, BlockPos pos, Vec3 hitPos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        AABB box = shape.bounds().move(pos).inflate(0.1D);
        return box.contains(hitPos);
    }

    private static void playStepSound(ClientLevel level, BlockState state, Vec3 hitPos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.distanceToSqr(hitPos) > MAX_SOUND_DISTANCE_SQR) {
            return;
        }
        BlockSoundSet soundSet = state.getSounds(level);
        if (soundSet.stepSound().isEmpty()) {
            return;
        }
        SoundEvent sound = soundSet.stepSound().get().value();
        long gameTime = level.getGameTime();
        SoundLimit limit = SOUND_LIMIT.get(sound);
        if (limit == null || limit.gameTime != gameTime) {
            SOUND_LIMIT.put(sound, new SoundLimit(gameTime, 1));
        } else if (limit.count >= 1) {
            return;
        } else {
            limit.count++;
        }
        float volume = soundSet.volume() * 0.6F;
        float pitch = soundSet.pitch() * (0.9F + level.getRandom().nextFloat() * 0.2F);
        level.playLocalSound(hitPos.x, hitPos.y, hitPos.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private static final class SoundLimit {
        final long gameTime;
        int count;

        SoundLimit(long gameTime, int count) {
            this.gameTime = gameTime;
            this.count = count;
        }
    }
}
