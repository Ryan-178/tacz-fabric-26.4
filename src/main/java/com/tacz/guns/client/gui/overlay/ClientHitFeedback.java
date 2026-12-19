package com.tacz.guns.client.gui.overlay;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.fabric.event.TaczEventBus;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * 命中反馈状态：命中/爆头/击杀的时间戳（画准星旁的 X 标记用）、命中与击杀音效、
 * 开火造成的准星扩散量。
 *
 * <p>数据来自服务端广播的 {@code ServerMessageGunHurt} / {@code ServerMessageGunKill}——
 * 它们已经在客户端投递 {@link EntityHurtByGunEvent.Post} 与 {@link EntityKillByGunEvent}，
 * 这里只是加两个监听器（对应上游 1.20.1 的 {@code ClientHitMark}）。</p>
 */
public final class ClientHitFeedback {
    /** 命中/击杀标记的显示时长（毫秒），与上游一致。 */
    public static final long KEEP_TIME_MS = 300L;
    /** 每次开火给准星加多少扩散像素，以及上限。 */
    private static final float KICK_PER_SHOT = 4.0F;
    private static final float MAX_KICK = 14.0F;

    private static volatile long hitTimestamp = -1L;
    private static volatile long killTimestamp = -1L;
    private static volatile long headshotTimestamp = -1L;
    /** 开火造成的额外准星扩散（像素），每帧指数衰减。 */
    private static float spreadKick = 0.0F;

    private ClientHitFeedback() {
    }

    public static void register() {
        TaczEventBus.addListener(EntityHurtByGunEvent.Post.class, ClientHitFeedback::onHurt);
        TaczEventBus.addListener(EntityKillByGunEvent.class, ClientHitFeedback::onKill);
    }

    private static boolean isLocalAttacker(LivingEntity attacker) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && attacker != null && player.equals(attacker);
    }

    private static void onHurt(EntityHurtByGunEvent.Post event) {
        if (!event.getLogicalSide().isClient() || event.getHurtEntity() == null || !isLocalAttacker(event.getAttacker())) {
            return;
        }
        long now = GunTime.nowMillis();
        hitTimestamp = now;
        boolean headshot = event.isHeadShot();
        if (headshot) {
            headshotTimestamp = now;
        }
        TimelessAPI.getGunDisplay(event.getGunDisplayId(), event.getGunId())
                .ifPresent(display -> SoundPlayManager.playHitSound(Minecraft.getInstance().player, display, headshot));
    }

    private static void onKill(EntityKillByGunEvent event) {
        if (!event.getLogicalSide().isClient() || !isLocalAttacker(event.getAttacker())) {
            return;
        }
        long now = GunTime.nowMillis();
        killTimestamp = now;
        if (event.isHeadShot()) {
            headshotTimestamp = now;
        }
        TimelessAPI.getGunDisplay(event.getGunDisplayId(), event.getGunId())
                .ifPresent(display -> SoundPlayManager.playKillSound(Minecraft.getInstance().player, display));
    }

    /** 开火时调用（预测成功、真正打出子弹的那一帧）。 */
    public static void onShoot() {
        spreadKick = Math.min(spreadKick + KICK_PER_SHOT, MAX_KICK);
    }

    /** 每帧推进：开火扩散按指数衰减（时间常数约 110ms）。 */
    public static void tick(float seconds) {
        if (spreadKick > 0.05F) {
            spreadKick *= (float) Math.exp(-seconds * 9.0D);
        } else {
            spreadKick = 0.0F;
        }
    }

    /**
     * 当前准星应张开的像素数。
     *
     * <p>开火扩散 + 移动扩散；瞄准时按比例收敛（完全开镜时准星本来就隐藏）。</p>
     */
    public static float getSpread(float aiming) {
        LocalPlayer player = Minecraft.getInstance().player;
        float movement = 0.0F;
        if (player != null) {
            double speed = player.getDeltaMovement().horizontalDistance();
            movement = (float) Math.min(speed * 26.0D, 7.0D);
            if (player.isSprinting()) {
                movement += 2.0F;
            }
        }
        float total = (spreadKick + movement) * (1.0F - 0.6F * aiming);
        return Math.max(0.0F, total);
    }

    public static long getHitTimestamp() {
        return hitTimestamp;
    }

    public static long getKillTimestamp() {
        return killTimestamp;
    }

    public static long getHeadshotTimestamp() {
        return headshotTimestamp;
    }

    public static void reset() {
        hitTimestamp = -1L;
        killTimestamp = -1L;
        headshotTimestamp = -1L;
        spreadKick = 0.0F;
    }
}