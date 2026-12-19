package com.tacz.guns.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * 枪械音效实例。
 *
 * <p>枪包的 ogg 是运行期才存在的（1050 个数据文件对应 1700 多个音效），不可能预先写进
 * {@code sounds.json}，所以 {@code SoundEvent.createVariableRangeEvent} 这条路走不通 ——
 * 注册表里没有这些 id。这里直接给 {@link SoundInstance} 喂一个指向
 * {@code assets/tacz/sounds/<gun>/<file>.ogg} 的 {@link Sound}，绕开注册表。</p>
 *
 * <p>26.4 把原来的 {@code resolve(SoundManager)} 换成了
 * {@link #resolveAndSelectSound(SoundManager)}，返回值表示「这个声音能不能播」。</p>
 */
public class GunSoundInstance extends AbstractSoundInstance {
    private final Identifier soundId;
    private final int attenuationDistance;
    private final boolean canPlay;
    @Nullable
    private final Entity followEntity;

    public GunSoundInstance(Identifier soundId, SoundSource source, float volume, float pitch,
                            Entity entity, int distance, boolean relative) {
        super(soundId, source, RandomSource.create(943));
        this.soundId = soundId;
        this.attenuationDistance = Math.max(1, distance);
        this.attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
        this.relative = relative;
        this.volume = volume;
        this.pitch = pitch;
        this.canPlay = entity == null || !entity.isSilent();
        this.followEntity = relative ? null : entity;
        double px = relative ? 0.0D : (entity == null ? 0.0D : entity.getX());
        double py = relative ? 0.0D : (entity == null ? 0.0D : entity.getY());
        double pz = relative ? 0.0D : (entity == null ? 0.0D : entity.getZ());
        this.x = px;
        this.y = py;
        this.z = pz;
        // 距离衰减：远处的枪声压下去，近处保持原音量。
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !relative) {
            double distSqr = player.distanceToSqr(px, py, pz);
            float falloff = 1.0F - Math.min(1.0F, (float) Math.sqrt(distSqr) / this.attenuationDistance);
            this.volume *= falloff * falloff;
        }
    }

    @Override
    public boolean resolveAndSelectSound(SoundManager manager) {
        // 直接用 id 当资源路径：assets/tacz/sounds/<path>.ogg（枪包音效已经拷到该目录下）。
        this.sound = new Sound(this.soundId, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F),
                1, Sound.Type.FILE, false, false, this.attenuationDistance);
        return true;
    }

    @Override
    public Sound getSound() {
        return this.sound;
    }

    @Override
    public WeighedSoundEvents getSoundEvent() {
        // 没有注册表条目，给个空的 weighed 事件即可（SoundEngine 只用它做字幕/事件派发）。
        return this.soundEvent;
    }

    @Override
    public boolean canPlaySound() {
        if (!this.canPlay) {
            return false;
        }
        return this.volume > 0.001F;
    }

    public Identifier getSoundId() {
        return soundId;
    }

    /** 每 tick 把发声点同步到实体位置：移动中换弹/连发的循环音才会跟着人走。 */
    public void followEntity() {
        if (this.followEntity != null && this.followEntity.isAlive()) {
            this.x = this.followEntity.getX();
            this.y = this.followEntity.getY();
            this.z = this.followEntity.getZ();
        }
    }
}
