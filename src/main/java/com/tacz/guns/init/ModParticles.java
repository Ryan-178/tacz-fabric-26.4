package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.particles.BulletHoleOption;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;

/** 自定义粒子类型注册（对应上游 {@code ModParticles}）。 */
public final class ModParticles {
    public static final ParticleType<BulletHoleOption> BULLET_HOLE = net.minecraft.core.Registry.register(
            BuiltInRegistries.PARTICLE_TYPE,
            Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "bullet_hole"),
            FabricParticleTypes.complex(BulletHoleOption::codec, BulletHoleOption::streamCodec));

    private ModParticles() {
    }

    /** 触发类加载与注册。 */
    public static void init() {
    }
}
