package com.tacz.guns.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * 移植占位：1.20.1 的音效索引与远端播放。26.4 音效改为数据驱动，
 * 真正的枪声广播等 M5 接入音频系统后再实现。
 */
public final class SoundManager {
    public static final String SHOOT_3P_SOUND = "shoot_3p";
    public static final String SILENCE_3P_SOUND = "silence_3p";

    private SoundManager() {
    }

    public static void sendSoundToNearby(LivingEntity shooter, int distance, Identifier gunId, Identifier gunDisplayId,
                                         String soundId, float volume, float pitch) {
        // 26.4：远端声音需要走 ServerLevel#playSound + 自定义 SoundEvent，留待 M5。
    }
}
