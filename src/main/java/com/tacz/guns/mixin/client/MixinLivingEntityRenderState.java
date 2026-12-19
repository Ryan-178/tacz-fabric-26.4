package com.tacz.guns.mixin.client;

import com.tacz.guns.client.render.GunThirdPersonState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** 给所有生物渲染状态挂上枪械第三人称姿态字段（默认「没拿枪」）。 */
@Mixin(LivingEntityRenderState.class)
public class MixinLivingEntityRenderState implements GunThirdPersonState {
    @Unique
    private String tacz$gunAnimation = null;
    @Unique
    private float tacz$gunAimingProgress = 0.0F;
    @Unique
    private java.lang.ref.WeakReference<net.minecraft.world.entity.LivingEntity> tacz$gunOwner =
            new java.lang.ref.WeakReference<>(null);

    @Override
    public void tacz$setGunPose(String animation, float aimingProgress) {
        this.tacz$gunAnimation = animation;
        this.tacz$gunAimingProgress = aimingProgress;
    }

    @Override
    public String tacz$getGunAnimation() {
        return this.tacz$gunAnimation;
    }

    @Override
    public float tacz$getGunAimingProgress() {
        return this.tacz$gunAimingProgress;
    }

    @Override
    public void tacz$setGunOwner(net.minecraft.world.entity.LivingEntity owner) {
        this.tacz$gunOwner = new java.lang.ref.WeakReference<>(owner);
    }

    @Override
    public net.minecraft.world.entity.LivingEntity tacz$getGunOwner() {
        return this.tacz$gunOwner.get();
    }
}