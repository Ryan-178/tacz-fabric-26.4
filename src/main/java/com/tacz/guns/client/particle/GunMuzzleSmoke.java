package com.tacz.guns.client.particle;

import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 枪口烟雾：用原版小烟雾粒子在枪口前方喷一小团，受 {@code RenderMuzzleSmoke} 开关控制。 */
public final class GunMuzzleSmoke {
    private GunMuzzleSmoke() {
    }

    public static void spawn(Player player, boolean silenced) {
        if (player == null || silenced || !RenderConfig.RENDER_MUZZLE_SMOKE.get()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 look = player.getLookAngle();
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = look.cross(up);
        if (right.lengthSqr() < 1.0E-4D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            right = right.normalize();
        }
        Vec3 muzzle = player.getEyePosition()
                .add(look.scale(1.15D))
                .add(right.scale(0.22D))
                .add(0.0D, -0.16D, 0.0D);
        int count = 3;
        for (int i = 0; i < count; i++) {
            double ox = (level.getRandom().nextDouble() - 0.5D) * 0.03D;
            double oy = (level.getRandom().nextDouble() - 0.5D) * 0.03D;
            double oz = (level.getRandom().nextDouble() - 0.5D) * 0.03D;
            double vx = look.x * 0.035D + ox;
            double vy = look.y * 0.035D + 0.012D + oy;
            double vz = look.z * 0.035D + oz;
            Particle particle = minecraft.particleEngine.createParticle(ParticleTypes.SMOKE,
                    muzzle.x + ox, muzzle.y + oy, muzzle.z + oz, vx, vy, vz);
            if (particle != null) {
                particle.scale(0.22F);
                particle.setLifetime(7 + level.getRandom().nextInt(5));
            }
        }
    }
}
