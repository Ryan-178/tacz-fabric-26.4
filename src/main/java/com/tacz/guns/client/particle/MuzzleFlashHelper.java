package com.tacz.guns.client.particle;

import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 开火时的枪口效果。
 *
 * <p>1.20.1 用 bedrock 模型里的 {@code muzzle} 骨骼做一组带贴图的四边形；那套几何依赖
 * 完整的枪模渲染管线（26.4 已经换成 {@code submitCustomGeometry}）。这里先用原版粒子
 * 近似：枪口位置喷一小簇火焰和烟，射速越高越密。等第一人称枪模接管后再换成贴图式火光。</p>
 */
public final class MuzzleFlashHelper {
    private MuzzleFlashHelper() {
    }

    /** 在玩家视线前方喷一簇枪口火焰。 */
    public static void spawn(Entity shooter, GunDisplayInstance display) {
        if (shooter == null || Minecraft.getInstance().level == null) {
            return;
        }
        Vec3 look = shooter.getLookAngle();
        Vec3 eye = shooter.getEyePosition();
        // 枪口大致在眼睛前 1.1 格、略偏右下，第一人称下不会糊住准星。
        Vec3 muzzle = eye.add(look.scale(1.1D))
                .add(new Vec3(0, -0.15D, 0))
                .add(look.cross(new Vec3(0, 1, 0)).scale(0.12D));
        float size = display == null ? 1.0F : Math.max(0.5F, display.getMuzzleFlashSize());
        int count = Math.round(2 * size);
        var level = Minecraft.getInstance().level;
        for (int i = 0; i < count; i++) {
            level.addParticle(ParticleTypes.FLAME,
                    muzzle.x, muzzle.y, muzzle.z,
                    look.x * 0.12D, look.y * 0.12D, look.z * 0.12D);
        }
        level.addParticle(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 0.0D, 0.02D, 0.0D);
    }
}
