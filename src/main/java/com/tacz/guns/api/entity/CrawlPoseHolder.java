package com.tacz.guns.api.entity;

/**
 * 由 {@link MixinPlayerCrawlPose} 混入 {@code Player}：记录「TACZ 匍匐」是否正在进行。
 *
 * <p>1.20.1 用 {@code Player#setForcedPose(Pose.SWIMMING)} 保持趴下姿态，26.4 删掉了
 * {@code forcedPose}，{@code Player#tick()} 每 tick 都会调 {@code updatePlayerPose()}
 * 把姿态按原版逻辑改回 STANDING。这里给 {@code Player} 加一个标记字段，
 * 由 {@code updatePlayerPose} 的 mixin 据此保持 SWIMMING。</p>
 */
public interface CrawlPoseHolder {
    boolean tacz$isCrawlingPose();

    void tacz$setCrawlingPose(boolean crawling);
}