package com.tacz.guns.event;

import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.config.util.AmmoBlockConfigRead;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.fabric.event.TaczEventBus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 子弹命中方块的附加效果：敲响铃铛、按配置破坏玻璃/脆弱方块。 */
public final class AmmoBlockHitEvents {
    private AmmoBlockHitEvents() {
    }

    public static void init() {
        TaczEventBus.addListener(AmmoHitBlockEvent.class, AmmoBlockHitEvents::onAmmoHitBlock);
    }

    private static void onAmmoHitBlock(AmmoHitBlockEvent event) {
        Level level = event.getLevel();
        BlockState state = event.getState();
        BlockHitResult hitResult = event.getHitResult();
        if (state.getBlock() instanceof BellBlock bell) {
            bell.attemptToRing(level, hitResult.getBlockPos(), hitResult.getDirection());
        }
        if (!AmmoConfig.DESTROY_GLASS.get()) {
            return;
        }
        BlockPos pos = hitResult.getBlockPos();
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness > AmmoConfig.DESTROY_BLOCK_HARDNESS_THRESHOLD.get()) {
            return;
        }
        EntityKineticBullet ammo = event.getAmmo();
        if (AmmoBlockConfigRead.canDestroy(state)) {
            level.destroyBlock(pos, false, ammo.getOwner());
        }
    }
}
