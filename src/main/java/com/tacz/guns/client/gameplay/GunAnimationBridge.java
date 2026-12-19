package com.tacz.guns.client.gameplay;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.client.animation.statemachine.GunAnimationConstant;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.AnimatedBedrockModel;
import com.tacz.guns.client.model.AnimatedModelCache;
import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 本地玩家的枪械动画桥。
 *
 * <p>1.20.1 里动画由 {@code AnimationStateMachine} 的节点回调直接驱动模型；
 * 26.4 这版状态机只保留「当前触发了哪个输入」这一层语义。这里把它翻译成枪包里的动画名，
 * 交给 {@link AnimatedBedrockModel} 播放——没有这一段，换弹、拉栓、检视、掏枪
 * 都只是数值在变，屏幕上永远是一个静止的模型。</p>
 *
 * <p>每 tick 调一次 {@link #tick(LocalPlayer)}，并且必须早于
 * {@code AnimatedModelCache.tickAll()}，这样动作在本 tick 就能看到第一帧。</p>
 */
public final class GunAnimationBridge {
    private static final String IDLE = "static_idle";
    /** 上一次看到的输入与触发时间：状态机会一直停在最后一个输入上，靠这两个值判断「有没有新动作」。 */
    private static String lastCondition = "";
    private static long lastTriggerTime = -1L;

    private GunAnimationBridge() {
    }

    public static void tick(LocalPlayer player) {
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return;
        }
        GunDisplayInstance display = TimelessAPI.getGunDisplay(stack).orElse(null);
        if (display == null || display.getModel() == null) {
            return;
        }
        AnimatedBedrockModel model = AnimatedModelCache.get(display.getModel(), display.getAnimation(), display.getDefaultAnimationType());
        if (model == null) {
            return;
        }
        // 音效必须挂在本机玩家身上：远端玩家的枪共用同一份模型实例，
        // 声音从别人身上发出来会直接听错方向。
        model.setSoundOwner(player);

        AnimationStateMachine<?> stateMachine = display.getAnimationStateMachine();
        String condition = stateMachine == null ? null : stateMachine.getCurrentAnimation();
        long triggerTime = stateMachine == null ? -1L : stateMachine.getAnimationStartTime();
        if (condition == null || condition.isEmpty()) {
            condition = "";
        }
        boolean fresh = !condition.equals(lastCondition) || triggerTime != lastTriggerTime;
        if (!fresh) {
            // 状态机的 currentAnimation 会一直停在最后一次输入上（没有「播完自动清空」的机制），
            // 所以这里只在「输入变了」或「又触发了一次（startTime 变了）」时才重启动作；
            // 否则每 tick 都会把 shoot 从头再播一遍，枪会永远卡在后坐姿势。
            if (model.getCurrentAnimation() == null) {
                String idle = idleName(model);
                if (idle != null) {
                    model.play(idle, true);
                }
            }
            return;
        }
        lastCondition = condition;
        lastTriggerTime = triggerTime;
        String target = resolve(condition, model, gun, stack, player);
        if (target == null) {
            return;
        }
        // 每次触发都从第一帧重来：连发时每颗子弹都要重新抬枪一次。
        model.restart(target, isLooping(target));
    }

    /** 状态机输入 → 枪包动画名；模型里没有对应动画时退回静止姿势。 */
    private static String resolve(String condition, AnimatedBedrockModel model,
                                  IGun gun, ItemStack stack, LocalPlayer player) {
        if (condition == null || condition.isEmpty()) {
            return idleName(model);
        }
        String[] candidates = switch (condition) {
            case GunAnimationConstant.INPUT_DRAW -> new String[]{"draw"};
            case GunAnimationConstant.INPUT_PUT_AWAY -> new String[]{"put_away"};
            case GunAnimationConstant.INPUT_RELOAD -> reloadCandidates(gun, stack, player);
            case GunAnimationConstant.INPUT_CANCEL_RELOAD -> new String[]{};
            case GunAnimationConstant.INPUT_INSPECT ->
                    hasBulletInBarrel(gun, stack) ? new String[]{"inspect"} : new String[]{"inspect_empty", "inspect"};
            case GunAnimationConstant.INPUT_INSPECT_BREAK_OUT -> new String[]{"unload", "inspect_empty", "inspect"};
            case GunAnimationConstant.INPUT_BOLT -> new String[]{"bolt", "reload_tactical"};
            case GunAnimationConstant.INPUT_FIRE_SELECT -> new String[]{"fire_select", "switch_auto", "switch_semi"};
            case GunAnimationConstant.INPUT_SHOOT -> new String[]{"shoot"};
            case GunAnimationConstant.INPUT_BAYONET_MUZZLE -> new String[]{"melee_bayonet", "melee_bayonet_1", "melee_bayonet_2", "melee_bayonet_3", "melee_push"};
            case GunAnimationConstant.INPUT_BAYONET_STOCK -> new String[]{"melee_stock", "melee_bayonet", "melee_bayonet_1", "melee_push"};
            case GunAnimationConstant.INPUT_BAYONET_PUSH -> new String[]{"melee_push", "melee_stock", "melee_bayonet", "melee_bayonet_1"};
            default -> new String[]{};
        };
        for (String candidate : candidates) {
            if (model.getAnimations().containsKey(candidate)) {
                return candidate;
            }
        }
        return idleName(model);
    }

    private static String[] reloadCandidates(IGun gun, ItemStack stack, LocalPlayer player) {
        ReloadState.StateType type = null;
        try {
            ReloadState state = IGunOperator.fromLivingEntity(player).getSynReloadState();
            type = state == null ? null : state.getStateType();
        } catch (RuntimeException ignored) {
            // 没有操作者上下文时退回按枪膛判断。
        }
        boolean empty;
        if (type != null && type.isReloading()) {
            empty = type.isReloadingEmpty();
        } else {
            empty = !hasBulletInBarrel(gun, stack);
        }
        return empty
                ? new String[]{"reload_empty", "reload_tactical"}
                : new String[]{"reload_tactical", "reload_empty"};
    }

    private static boolean hasBulletInBarrel(IGun gun, ItemStack stack) {
        try {
            return gun.hasBulletInBarrel(stack);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** 静止姿势：动能枪用 static_idle，其余枪可能只有 static_auto。 */
    private static String idleName(AnimatedBedrockModel model) {
        for (String name : new String[]{IDLE, "static_auto", "idle"}) {
            if (model.getAnimations().containsKey(name)) {
                return name;
            }
        }
        return null;
    }

    private static boolean isLooping(String animationName) {
        return IDLE.equals(animationName) || "static_auto".equals(animationName) || "idle".equals(animationName);
    }
}
