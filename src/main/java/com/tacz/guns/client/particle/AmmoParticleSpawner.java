package com.tacz.guns.client.particle;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.AmmoParticleConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** 子弹拖尾粒子：优先用枪械 display 的 {@code particle}，没有则用弹药 display 的。 */
public final class AmmoParticleSpawner {
    private AmmoParticleSpawner() {
    }

    public static void addParticle(Entity entity) {
        if (!(entity instanceof EntityKineticBullet bullet)) {
            return;
        }
        AmmoParticleConfig config = null;
        var gunDisplay = TimelessAPI.getGunDisplay(bullet.getGunDisplayId(), bullet.getGunId());
        if (gunDisplay.isPresent()) {
            config = gunDisplay.get().getParticle();
        }
        if (config == null) {
            var ammoDisplay = TimelessAPI.getClientAmmoIndex(bullet.getAmmoId())
                    .map(com.tacz.guns.client.resource.index.ClientAmmoIndex::getDisplay);
            if (ammoDisplay.isPresent()) {
                config = ammoDisplay.get().getParticle();
            }
        }
        if (config == null) {
            return;
        }
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        if (engine == null) {
            return;
        }
        RandomSource random = bullet.getRandom();
        Entity owner = bullet.getOwner();
        Vec3 movement = bullet.getDeltaMovement();
        for (int i = 0; i < config.count; i++) {
            double r = random.nextDouble();
            double px = bullet.getX() + random.nextGaussian() * config.deltaX + r * movement.x;
            double py = bullet.getY() + random.nextGaussian() * config.deltaY + r * movement.y;
            double pz = bullet.getZ() + random.nextGaussian() * config.deltaZ + r * movement.z;
            if (owner != null && owner.distanceToSqr(px, py, pz) <= 9.0D) {
                continue;
            }
            double vx = random.nextGaussian() * config.speed;
            double vy = random.nextGaussian() * config.speed;
            double vz = random.nextGaussian() * config.speed;
            Particle particle = engine.createParticle(config.options, px, py, pz, vx, vy, vz);
            if (particle != null) {
                particle.setLifetime(config.lifeTime);
            }
        }
    }
}
