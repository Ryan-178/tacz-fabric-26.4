package com.tacz.guns.mixin;

import com.tacz.guns.api.entity.CrawlPoseHolder;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4 的 {@code Player#updatePlayerPose()} 每 tick 根据原版条件重算姿态（STANDING/CROUCHING/...），
 * 没有 1.20.1 的 {@code forcedPose} 可覆盖。客户端 {@code LocalPlayerCrawl} 与服务端
 * {@code LivingEntityCrawl} 通过 {@link CrawlPoseHolder} 写入匍匐标记；标记为真时
 * 这里直接保持 {@code Pose.SWIMMING} 并取消原版重算，松开/起身后标记清除，姿态自然恢复。
 */
@Mixin(Player.class)
public abstract class MixinPlayerCrawlPose implements CrawlPoseHolder {
    @Unique
    private boolean tacz$crawlPose = false;

    @Override
    public boolean tacz$isCrawlingPose() {
        return tacz$crawlPose;
    }

    @Override
    public void tacz$setCrawlingPose(boolean crawling) {
        tacz$crawlPose = crawling;
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void tacz$keepCrawlPose(CallbackInfo ci) {
        if (!tacz$crawlPose) {
            return;
        }
        Player self = (Player) (Object) this;
        // 进入旁观/乘坐载具时不再强行保持趴姿。
        if (self.isSpectator() || self.isPassenger()) {
            tacz$crawlPose = false;
            return;
        }
        if (self.getPose() != Pose.SWIMMING) {
            self.setPose(Pose.SWIMMING);
        }
        ci.cancel();
    }
}