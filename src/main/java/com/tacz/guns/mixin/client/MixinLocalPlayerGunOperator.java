package com.tacz.guns.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.client.gameplay.LocalPlayerAim;
import com.tacz.guns.client.gameplay.LocalPlayerBolt;
import com.tacz.guns.client.gameplay.LocalPlayerCrawl;
import com.tacz.guns.client.gameplay.LocalPlayerDataHolder;
import com.tacz.guns.client.gameplay.LocalPlayerDraw;
import com.tacz.guns.client.gameplay.LocalPlayerFireSelect;
import com.tacz.guns.client.gameplay.LocalPlayerInspect;
import com.tacz.guns.client.gameplay.LocalPlayerMelee;
import com.tacz.guns.client.gameplay.LocalPlayerReload;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.gameplay.LocalPlayerUnload;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把 {@link IClientPlayerGunOperator} 装到 {@link LocalPlayer} 上。
 *
 * <p>客户端所有枪械动作（开火、换弹、拉栓、检视、切模式、瞄准、爬行、近战）都从这里进入，
 * 具体逻辑在 {@code client/gameplay/LocalPlayer*} 里，与 1.20.1 完全一致。</p>
 *
 * <p>与服务端对称：服务端 {@code MixinLivingEntityGunOperator} 管判定与数值同步，
 * 这里管本地预测与发包，两边通过 {@code ClientMessage*} / {@code ServerMessage*} 对齐。</p>
 */
@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayerGunOperator implements IClientPlayerGunOperator {
    @Unique
    private final LocalPlayer tacz$player = (LocalPlayer) (Object) this;
    @Unique
    private final LocalPlayerDataHolder tacz$data = new LocalPlayerDataHolder(tacz$player);
    @Unique
    private final LocalPlayerAim tacz$aim = new LocalPlayerAim(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerCrawl tacz$crawl = new LocalPlayerCrawl(tacz$player);
    @Unique
    private final LocalPlayerBolt tacz$bolt = new LocalPlayerBolt(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerDraw tacz$draw = new LocalPlayerDraw(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerFireSelect tacz$fireSelect = new LocalPlayerFireSelect(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerMelee tacz$melee = new LocalPlayerMelee(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerInspect tacz$inspect = new LocalPlayerInspect(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerReload tacz$reload = new LocalPlayerReload(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerUnload tacz$unload = new LocalPlayerUnload(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerShoot tacz$shoot = new LocalPlayerShoot(tacz$data, tacz$player);
    @Unique
    private final LocalPlayerSprint tacz$sprint = new LocalPlayerSprint(tacz$data, tacz$player);

    @Override
    public ShootResult shoot() {
        if (tacz$data.isTimedStateLocked()) {
            return ShootResult.COOL_DOWN;
        }
        tacz$data.autoReloadSuppressed = false;
        tacz$reload.cancelReload();
        return tacz$shoot.shoot();
    }

    @Override
    public void draw(ItemStack lastItem) {
        tacz$draw.draw(lastItem);
    }

    @Override
    public void bolt() {
        tacz$bolt.bolt();
    }

    @Override
    public void reload() {
        com.tacz.guns.GunMod.LOGGER.debug("[TACZ] 换弹按键：限时状态锁={}", tacz$data.isTimedStateLocked());
        if (tacz$data.isTimedStateLocked()) {
            return;
        }
        tacz$data.autoReloadSuppressed = false;
        tacz$reload.reload();
    }

    @Override
    public void unloadAmmo() {
        tacz$unload.unloadAmmo();
    }

    @Override
    public void inspect() {
        tacz$inspect.inspect();
    }

    @Override
    public void fireSelect() {
        tacz$fireSelect.fireSelect();
    }

    @Override
    public void melee() {
        tacz$melee.melee();
    }

    @Override
    public void aim(boolean isAim) {
        tacz$aim.aim(isAim);
    }

    @Override
    public void crawl(boolean isCrawl) {
        tacz$crawl.crawl(isCrawl);
    }

    @Override
    public boolean isAim() {
        return tacz$aim.isAim();
    }

    @Override
    public boolean isCrawl() {
        return tacz$crawl.isCrawling();
    }

    @Override
    public LocalPlayerDataHolder getDataHolder() {
        return tacz$data;
    }

    @Override
    public float getClientAimingProgress(float partialTicks) {
        return tacz$aim.getClientAimingProgress(partialTicks);
    }

    @Override
    public long getClientShootCoolDown() {
        return tacz$shoot.getClientShootCoolDown();
    }

    @Override
    public boolean isReadyToDraw() {
        return tacz$draw.readyToDraw;
    }

    @Override
    public void resetDraw() {
        tacz$draw.readyToDraw = false;
    }

    @Override
    public boolean chargeShoot(boolean isCharge) {
        if (tacz$data.isTimedStateLocked()) {
            return false;
        }
        if (isCharge) {
            tacz$data.autoReloadSuppressed = false;
        }
        boolean canShoot = tacz$shoot.chargeShoot(isCharge);
        if (isCharge && !canShoot) {
            tacz$reload.cancelReload();
        }
        return canShoot;
    }

    @Override
    public float getChargeProgress() {
        return tacz$data.chargeProgress;
    }

    @Override
    public boolean isCharging() {
        return tacz$data.isCharging;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void tacz$tickClientGunStates(CallbackInfo ci) {
        LocalPlayer player = tacz$player;
        if (!player.level().isClientSide()) {
            return;
        }
        tacz$aim.tickAimingProgress();
        tacz$crawl.tickCrawl();
        tacz$data.tickStateLock();
        tacz$bolt.tickAutoBolt();
        player.setSprinting(tacz$sprint.getProcessedSprintStatus(player.isSprinting()));
    }

    /** 冲刺会打断换弹：先取消换弹，再把冲刺状态交给枪械速度修正。 */
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;setSprinting(Z)V"))
    private void tacz$swapSprintStatus(LocalPlayer player, boolean sprinting, Operation<Void> original) {
        if (sprinting) {
            tacz$reload.cancelReload();
        }
        original.call(player, tacz$sprint.getProcessedSprintStatus(sprinting));
    }

    @Inject(method = "respawn", at = @At("RETURN"))
    private void tacz$onRespawn(CallbackInfo ci) {
        tacz$data.reset();
        draw(ItemStack.EMPTY);
    }
}
