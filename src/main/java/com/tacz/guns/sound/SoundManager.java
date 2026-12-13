package com.tacz.guns.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * 枪械音效键。
 *
 * <p>键名与枪包 {@code display/guns/*_display.json} 里 {@code sounds} 对象的键一一对应，
 * 客户端按这些键去显示数据里找音效 id。</p>
 */
public final class SoundManager {
    /** 自己听到的射击声。 */
    public static final String SHOOT_SOUND = "shoot";
    /** 其他玩家听到的射击声。 */
    public static final String SHOOT_3P_SOUND = "shoot_3p";
    /** 消音器射击声。 */
    public static final String SILENCE_SOUND = "silence";
    /** 其他玩家听到的消音器射击声。 */
    public static final String SILENCE_3P_SOUND = "silence_3p";
    /** 刺刀音。 */
    public static final String MELEE_BAYONET = "melee_bayonet";
    /** 推人音。 */
    public static final String MELEE_PUSH = "melee_push";
    /** 枪托砸击音。 */
    public static final String MELEE_STOCK = "melee_stock";
    /** 空仓扣扳机。 */
    public static final String DRY_FIRE_SOUND = "dry_fire";
    /** 空仓换弹。 */
    public static final String RELOAD_EMPTY_SOUND = "reload_empty";
    /** 战术换弹。 */
    public static final String RELOAD_TACTICAL_SOUND = "reload_tactical";
    /** 空仓检视。 */
    public static final String INSPECT_EMPTY_SOUND = "inspect_empty";
    /** 普通检视。 */
    public static final String INSPECT_SOUND = "inspect";
    /** 切枪切入。 */
    public static final String DRAW_SOUND = "draw";
    /** 切枪收起。 */
    public static final String PUT_AWAY_SOUND = "put_away";
    /** 拉栓。 */
    public static final String BOLT_SOUND = "bolt";
    /** 卸弹。 */
    public static final String UNLOAD_SOUND = "unload";
    /** 切换开火模式。 */
    public static final String FIRE_SELECT = "fire_select";
    /** 爆头击中。 */
    public static final String HEAD_HIT_SOUND = "head_hit";
    /** 普通命中。 */
    public static final String FLESH_HIT_SOUND = "flesh_hit";
    /** 击杀。 */
    public static final String KILL_SOUND = "kill";
    /** 卸配件。 */
    public static final String UNINSTALL_SOUND = "uninstall";
    /** 装配件。 */
    public static final String INSTALL_SOUND = "install";

    private SoundManager() {
    }

    /** 把枪声广播给附近的其他玩家（第 3 人称枪声）。由网络层的音效消息承接。 */
    public static void sendSoundToNearby(LivingEntity shooter, int distance, Identifier gunId, Identifier gunDisplayId,
                                         String soundId, float volume, float pitch) {
        com.tacz.guns.network.NetworkHandler.sendSoundToNearby(shooter, distance, gunId, gunDisplayId, soundId, volume, pitch);
    }
}
