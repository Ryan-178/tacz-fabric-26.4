package com.tacz.guns.client.sound;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.client.resource.pojo.SoundData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.sound.SoundManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户端枪械音效播放。
 *
 * <p>枪包的音效是运行期数据（每个枪包自带 {@code tacz_sounds} 目录，1700 多个 ogg），
 * 没有办法走原版的 {@code SoundEvent} 注册表，所以这里全部用
 * {@link GunSoundInstance} 直接喂资源路径。</p>
 *
 * <p>同时维护一张「正在播的枪声」表：同一把枪的循环音（换弹、检视）在状态切换时
 * 需要能精确停掉，否则会出现换弹音叠在一起。</p>
 */
public final class SoundPlayManager {
    /** 同一把枪同一类音效最多同时存在的实例数。 */
    private static final int CONCURRENCY_LIMIT = 4;
    private static final int DEFAULT_DISTANCE = 64;

    /** key = 显示文件 + 音效键，值 = 正在播的实例（先进先出）。 */
    private static final Map<String, ArrayDeque<GunSoundInstance>> TRACKED = new HashMap<>();
    private static final List<GunSoundInstance> ALL = new ArrayList<>();

    private SoundPlayManager() {
    }

    // ---------------------------------------------------------------- 基础播放

    @Nullable
    public static GunSoundInstance playSound(Entity entity, @Nullable SoundData data, float volume, float pitch,
                                             int distance, boolean mono) {
        if (data == null || entity == null || Minecraft.getInstance().level == null) {
            return null;
        }
        RandomSource random = entity.level().getRandom();
        float resolvedVolume = data.resolveVolume(random, volume);
        float resolvedPitch = data.resolvePitch(random, pitch);
        GunSoundInstance instance = new GunSoundInstance(data.getSound(), SoundSource.PLAYERS,
                resolvedVolume, resolvedPitch, entity, Math.max(1, distance), mono);
        Minecraft.getInstance().getSoundManager().play(instance);
        ALL.add(instance);
        return instance;
    }

    @Nullable
    public static GunSoundInstance playSound(Entity entity, @Nullable Identifier soundId, float volume, float pitch) {
        if (soundId == null) {
            return null;
        }
        return playSound(entity, SoundData.of(soundId), volume, pitch, DEFAULT_DISTANCE, false);
    }

    // ---------------------------------------------------------------- 单发音效

    public static void playDryFireSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.DRY_FIRE_SOUND, 1.0F, 1.0F);
    }

    public static void playShootSound(Entity entity, GunDisplayInstance display, GunData gunData) {
        play(entity, display, SoundManager.SHOOT_SOUND, 1.0F, 1.0F);
        // 远端枪声：第三人称音效由服务端广播（这里只在本机补一份 3P 混音，避免只有自己听得见）。
        play(entity, display, SoundManager.SHOOT_3P_SOUND, 0.7F, 1.0F);
    }

    public static void playSilenceSound(Entity entity, GunDisplayInstance display, GunData gunData) {
        play(entity, display, SoundManager.SILENCE_SOUND, 1.0F, 1.0F);
        play(entity, display, SoundManager.SILENCE_3P_SOUND, 0.5F, 1.0F);
    }

    /** 换弹音：{@code empty} 为真时放空仓换弹，否则放战术换弹。 */
    public static void playReloadSound(Entity entity, GunDisplayInstance display, boolean empty) {
        String key = empty ? SoundManager.RELOAD_EMPTY_SOUND : SoundManager.RELOAD_TACTICAL_SOUND;
        GunSoundInstance instance = play(entity, display, key, 1.0F, 1.0F);
        track(display, key, instance);
    }

    public static void playPutAwaySound(Entity entity, GunDisplayInstance display) {
        stopAllGunSounds();
        track(display, SoundManager.PUT_AWAY_SOUND, play(entity, display, SoundManager.PUT_AWAY_SOUND, 1.0F, 1.0F));
    }

    public static void playDrawSound(Entity entity, GunDisplayInstance display) {
        stopAllGunSounds();
        track(display, SoundManager.DRAW_SOUND, play(entity, display, SoundManager.DRAW_SOUND, 1.0F, 1.0F));
    }

    public static void playBoltSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.BOLT_SOUND, 1.0F, 1.0F);
    }

    public static void playFireSelectSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.FIRE_SELECT, 1.0F, 1.0F);
    }

    public static void playFireSelectSound(Entity entity, ClientGunIndex gunIndex) {
        if (gunIndex == null) {
            return;
        }
        play(entity, gunIndex.getDefaultDisplay(), SoundManager.FIRE_SELECT, 1.0F, 1.0F);
    }

    public static void playInspectSound(Entity entity, GunDisplayInstance display, boolean empty) {
        String key = empty ? SoundManager.INSPECT_EMPTY_SOUND : SoundManager.INSPECT_SOUND;
        stopPlayGunSound(display, SoundManager.INSPECT_SOUND);
        stopPlayGunSound(display, SoundManager.INSPECT_EMPTY_SOUND);
        track(display, key, play(entity, display, key, 1.0F, 1.0F));
    }

    public static void playInspectSound(Entity entity, ClientGunIndex gunIndex, boolean empty) {
        if (gunIndex == null) {
            return;
        }
        GunDisplayInstance display = gunIndex.getDefaultDisplay();
        String key = empty ? SoundManager.INSPECT_EMPTY_SOUND : SoundManager.INSPECT_SOUND;
        stopPlayGunSound(display, SoundManager.INSPECT_SOUND);
        stopPlayGunSound(display, SoundManager.INSPECT_EMPTY_SOUND);
        track(display, key, play(entity, display, key, 1.0F, 1.0F));
    }

    public static void playMeleeStockSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.MELEE_STOCK, 1.0F, 1.0F);
    }

    public static void playMeleeBayonetSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.MELEE_BAYONET, 1.0F, 1.0F);
    }

    public static void playMeleePushSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.MELEE_PUSH, 1.0F, 1.0F);
    }

    /**
     * 播放别的玩家开枪时收到的那一条声音。
     *
     * <p>音效 id 按「显示文件 id 的路径 + 音效名」拼出来：显示文件是
     * {@code tacz:ak47}，音效名是 {@code shoot}，则资源是
     * {@code assets/tacz/sounds/ak47/shoot.ogg}。</p>
     */
    public static void playMessageSound(com.tacz.guns.network.message.ServerMessageSound message) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(message.getEntityId());
        if (entity == null || entity.isSilent()) {
            return;
        }
        Identifier displayId = message.getGunDisplayId();
        String name = message.getSoundName();
        Identifier soundId = Identifier.fromNamespaceAndPath(displayId.getNamespace(),
                displayId.getPath() + "/" + name);
        GunSoundInstance instance = new GunSoundInstance(soundId, net.minecraft.sounds.SoundSource.PLAYERS,
                message.getVolume(), message.getPitch(), entity, message.getDistance(), false);
        net.minecraft.client.Minecraft.getInstance().getSoundManager().play(instance);
    }

    public static void playUnloadSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.UNLOAD_SOUND, 1.0F, 1.0F);
    }

    public static void playInstallSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.INSTALL_SOUND, 1.0F, 1.0F);
    }

    public static void playUninstallSound(Entity entity, GunDisplayInstance display) {
        play(entity, display, SoundManager.UNINSTALL_SOUND, 1.0F, 1.0F);
    }

    @Nullable
    private static GunSoundInstance play(Entity entity, @Nullable GunDisplayInstance display, String key,
                                         float volume, float pitch) {
        if (display == null) {
            return null;
        }
        // 并发限制：同一把枪的同一类音效超过上限先停最早的，避免连发时爆音。
        ArrayDeque<GunSoundInstance> deque = TRACKED.get(trackKey(display, key));
        if (deque != null) {
            while (deque.size() >= CONCURRENCY_LIMIT) {
                GunSoundInstance oldest = deque.pollFirst();
                stop(oldest);
            }
        }
        return playSound(entity, display.getSound(key), volume, pitch, DEFAULT_DISTANCE, false);
    }

    // ---------------------------------------------------------------- 停止

    public static void stopPlayGunSound(GunDisplayInstance display, String key) {
        ArrayDeque<GunSoundInstance> deque = TRACKED.remove(trackKey(display, key));
        if (deque != null) {
            for (GunSoundInstance instance : deque) {
                stop(instance);
            }
        }
    }

    public static void stopPlayGunSound(GunDisplayInstance display) {
        if (display == null) {
            return;
        }
        String prefix = trackKey(display, "");
        List<String> keys = new ArrayList<>(TRACKED.keySet());
        for (String key : keys) {
            if (key.startsWith(prefix)) {
                stopPlayGunSound(display, key.substring(prefix.length()));
            }
        }
    }

    public static void stopPlayGunSound() {
        stopAllGunSounds();
    }

    public static void stopAllGunSounds() {
        for (GunSoundInstance instance : ALL) {
            stop(instance);
        }
        ALL.clear();
        TRACKED.clear();
    }

    public static void clear() {
        ALL.clear();
        TRACKED.clear();
    }

    private static void track(GunDisplayInstance display, String key, @Nullable GunSoundInstance instance) {
        if (display == null || instance == null) {
            return;
        }
        TRACKED.computeIfAbsent(trackKey(display, key), k -> new ArrayDeque<>()).addLast(instance);
    }

    private static String trackKey(GunDisplayInstance display, String key) {
        Identifier file = display.getSourceFile();
        return (file == null ? "unknown" : file.toString()) + "#" + key;
    }

    private static void stop(@Nullable GunSoundInstance instance) {
        if (instance == null) {
            return;
        }
        try {
            Minecraft.getInstance().getSoundManager().stop(instance);
        } catch (RuntimeException ignored) {
            // 声音已经自然结束的情况。
        }
    }
}
