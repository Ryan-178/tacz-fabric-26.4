package com.tacz.guns.util;

import com.tacz.guns.config.common.AmmoConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 弹药爆炸入口。
 *
 * <p>1.20.1 的实现是自建 {@code ProjectileExplosion extends Explosion}，手工做方块射线、实体伤害、
 * 击退，再用 {@code ClientboundExplodePacket} 手工同步。26.4 把这一整套收进了
 * {@link net.minecraft.world.level.ServerExplosion}，并提供 {@link ExplosionDamageCalculator}
 * 作为可插拔的伤害/击退策略，所以这里改成「构造计算器 + 调 {@code Level#explode}」，
 * 不再需要自建爆炸子类和手工发包。</p>
 */
public final class ExplodeUtil {
    private ExplodeUtil() {
    }

    public static void createExplosion(Entity owner, Entity exploder, float damage, float radius,
                                       boolean knockback, boolean destroy, Vec3 hitPos) {
        // 半径无效时跳过爆炸，避免伤害和击退计算出现 NaN
        if (!Float.isFinite(radius) || radius <= 0) {
            return;
        }
        if (!(exploder.level() instanceof ServerLevel level)) {
            return;
        }
        // 依据配置文件读取方块破坏方式
        Level.ExplosionInteraction interaction = destroy
                ? Level.ExplosionInteraction.TNT
                : Level.ExplosionInteraction.NONE;
        DamageSource source = level.damageSources().explosion(exploder, owner);
        ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
            @Override
            public float getEntityDamageAmount(Explosion explosion, Entity entity, float amount) {
                // 弹药的爆炸伤害优先于原版按半径衰减出来的数值，取两者最大值
                return Math.max(amount, damage);
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return knockback && AmmoConfig.EXPLOSIVE_AMMO_KNOCK_BACK.get() ? 1.0F : 0.0F;
            }
        };
        level.explode(exploder, source, calculator, hitPos.x(), hitPos.y(), hitPos.z(), radius,
                AmmoConfig.EXPLOSIVE_AMMO_FIRE.get(), interaction);
    }
}
