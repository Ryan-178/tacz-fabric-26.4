package com.tacz.guns.client.particle;

import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/**
 * 贴在方块表面的弹孔贴花：复用命中方块自身的贴图（取四分之一区域并压暗），
 * 朝向由命中面方向决定，而不是永远面向摄像机。
 */
public class BulletHoleParticle extends TerrainParticle {
    private final Direction direction;
    private final BlockPos pos;
    private final Quaternionf rotation;
    private boolean valid = true;

    public BulletHoleParticle(ClientLevel level, double x, double y, double z, Direction direction,
                              BlockPos pos, BlockState state) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D, state, pos);
        this.direction = direction;
        this.pos = pos;
        this.rotation = new Quaternionf(direction.getRotation());
        this.hasPhysics = false;
        this.quadSize = 0.07F;
        this.gravity = 0.0F;
        this.lifetime = Math.max(1, RenderConfig.BULLET_HOLE_PARTICLE_LIFE.get());
        // 压暗成弹孔色并略微透明。
        this.rCol = 0.18F;
        this.gCol = 0.18F;
        this.bCol = 0.18F;
        this.alpha = 0.85F;
    }

    @Override
    public void tick() {
        if (!valid || this.age++ >= this.lifetime || this.level.getBlockState(pos).isAir()) {
            this.remove();
            return;
        }
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        if (!valid) {
            return;
        }
        this.extractRotatedQuad(state, camera, this.rotation, partialTick);
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT_TERRAIN;
    }
}
