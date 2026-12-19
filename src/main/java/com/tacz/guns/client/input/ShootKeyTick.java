package com.tacz.guns.client.input;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.client.sound.SoundPlayManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 左键开火的每 tick 判定，对齐上游 {@code ShootKey.autoShoot}。
 *
 * <p>关键规则：只有 {@link FireMode#AUTO}（以及开启连发的 BURST）允许按住不放持续开火；
 * SEMI / BURST 单轮 / 栓动等模式在扳机按住的整个期间只打第一枪，必须先松开再按。</p>
 */
public final class ShootKeyTick {
    /** 本次按住扳机期间是否已经成功开过一枪（非全自动模式据此禁止连发）。 */
    private static boolean lastTimeShootSuccess = false;
    /** startAttack 记下的「按下瞬间」：低帧率时按下与松开可能落在同一帧内，单靠轮询 isDown 会漏掉快速单击。 */
    private static volatile boolean pressQueued = false;

    private ShootKeyTick() {
    }

    /** 拿枪左键按下的边沿事件（由 MixinMinecraftGunInput.startAttack 调用）。 */
    public static void onGunClick() {
        pressQueued = true;
    }

    public static void tick(LocalPlayer player) {
        LocalPlayerSprint.stopSprint = false;
        Minecraft mc = Minecraft.getInstance();
        if (player == null || player.isSpectator()) {
            lastTimeShootSuccess = false;
            pressQueued = false;
            return;
        }
        boolean inGame = mc.mouseHandler.isMouseGrabbed();
        ItemStack mainHandItem = player.getMainHandItem();
        if (!(mainHandItem.getItem() instanceof IGun iGun)) {
            lastTimeShootSuccess = false;
            return;
        }
        boolean queued = pressQueued;
        pressQueued = false;
        boolean isShootDown = inGame && (queued || mc.options.keyAttack.isDown());
        FireMode fireMode = iGun.getFireMode(mainHandItem);
        boolean isBurstAuto = fireMode == FireMode.BURST
                && TimelessAPI.getClientGunIndex(iGun.getGunId(mainHandItem))
                        .map(ClientGunIndex::getGunData)
                        .map(data -> data.getBurstData() != null && data.getBurstData().isContinuousShoot())
                        .orElse(false);
        boolean canContinuouslyShoot = fireMode == FireMode.AUTO || isBurstAuto;
        boolean shouldCharge = isShootDown && (canContinuouslyShoot || !lastTimeShootSuccess);
        IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
        if (operator.chargeShoot(shouldCharge)) {
            if (!canContinuouslyShoot && lastTimeShootSuccess) {
                // 非全自动：按住不放期间不允许第二枪，也不应继续蓄力。
                LocalPlayerSprint.stopSprint = true;
                return;
            }
            if (operator.shoot() == ShootResult.SUCCESS) {
                lastTimeShootSuccess = true;
                LocalPlayerSprint.stopSprint = true;
            }
        }
        if (isShootDown) {
            LocalPlayerSprint.stopSprint = true;
        } else {
            lastTimeShootSuccess = false;
            SoundPlayManager.resetDryFireSound();
        }
    }
}