package com.tacz.guns.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 客户端音效播放器（最小实现）。
 *
 * <p>1.20.1 版自己维护了一套「跟随实体的循环音效」表，用来做枪声尾音与换弹循环音。
 * 26.4 的 {@code SoundEngine} 内部结构变化较大，这里先退到原版 {@code Level#playLocalSound}
 * 能覆盖的部分：一次性音效照常播，循环音先按一次性播（后续要补的是循环与淡出）。</p>
 */
public final class SoundPlayManager {
    private SoundPlayManager() {
    }

    /** 在实体位置播放一次性音效。 */
    public static void playSound(Entity entity, Identifier soundId, float volume, float pitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || entity == null) {
            return;
        }
        Vec3 pos = entity.position();
        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(soundId).ifPresent(event ->
                minecraft.level.playLocalSound(pos.x, pos.y, pos.z, event.value(), entity.getSoundSource(), volume, pitch, false));
    }

    /** 停止某个实体身上的循环音效；最小实现下没有循环音，直接空转。 */
    public static void stopSound(Entity entity) {
    }

    /** 停止某个显示实例上的指定音轨。 */
    public static void stopPlayGunSound(Object display, Object sound) {
    }

    /** 停止某个显示实例上的所有枪械音。 */
    public static void stopPlayGunSound(Object display) {
    }

    /** 空仓扣扳机声。 */
    public static void playDryFireSound(Entity entity, Object display) {
    }

    /** 消音器枪声。 */
    public static void playSilenceSound(Entity entity, Object display, Object gunData) {
    }

    /** 普通枪声。 */
    public static void playShootSound(Entity entity, Object display, Object gunData) {
    }


    /** 换弹音（开始/结束用 {@code start} 区分）。 */
    public static void playReloadSound(Entity entity, Object display, boolean start) {
    }

    /** 收枪音。 */
    public static void playPutAwaySound(Entity entity, Object display) {
    }

    /** 枪托近战音。 */
    public static void playMeleeStockSound(Entity entity, Object display) {
    }

    /** 刺刀近战音。 */
    public static void playMeleePushSound(Entity entity, Object display) {
    }

    /** 拉栓音。 */
    public static void playBoltSound(Entity entity, Object display) {
    }

    /** 切枪音。 */
    public static void playDrawSound(Entity entity, Object display) {
    }

    /** 瞄准镜开合音。 */
    public static void playZoomSound(Entity entity, Object display) {
    }

    /** 切枪模式音。 */
    public static void playFireSelectSound(Entity entity, Object display) {
    }

    /** 无参版本：停掉当前所有枪械音。 */
    public static void stopPlayGunSound() {
    }

    /** 检视音。 */
    public static void playInspectSound(Entity entity, Object display, boolean noAmmo) {
    }

    /** 刺刀音。 */
    public static void playMeleeBayonetSound(Entity entity, Object display) {
    }

    /** 停止所有枪械音（切物品、退出世界时调用）。 */
    public static void stopAllGunSounds() {
    }

    /** 清空所有循环音效（切维度、退出世界时调用）。 */
    public static void clear() {
    }
}
