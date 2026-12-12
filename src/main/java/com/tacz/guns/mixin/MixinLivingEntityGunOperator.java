package com.tacz.guns.mixin;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.KnockBackModifier;
import com.tacz.guns.api.entity.ReloadState;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.entity.shooter.LivingEntityAim;
import com.tacz.guns.entity.shooter.LivingEntityAmmoCheck;
import com.tacz.guns.entity.shooter.LivingEntityBolt;
import com.tacz.guns.entity.shooter.LivingEntityCrawl;
import com.tacz.guns.entity.shooter.LivingEntityDrawGun;
import com.tacz.guns.entity.shooter.LivingEntityFireSelect;
import com.tacz.guns.entity.shooter.LivingEntityHeat;
import com.tacz.guns.entity.shooter.LivingEntityMelee;
import com.tacz.guns.entity.shooter.LivingEntityReload;
import com.tacz.guns.entity.shooter.LivingEntityShoot;
import com.tacz.guns.entity.shooter.LivingEntitySpeedModifier;
import com.tacz.guns.entity.shooter.LivingEntitySprint;
import com.tacz.guns.entity.shooter.LivingEntityUnload;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.entity.shooter.GunScriptGuard;
import com.tacz.guns.entity.sync.ModSyncedEntityData;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

/**
 * 让所有 {@link LivingEntity} 都具备枪械操作能力。
 *
 * <p>1.20.1 里这是 Forge 的 {@code LivingEntityMixin}，业务逻辑放在独立的
 * {@code entity/shooter/*} 类中，Mixin 只负责把它们聚合成 {@link IGunOperator}。
 * 26.4 / Fabric 下结构不变，只是把 {@code @Unique} 字段与 tick 注入照搬过来。</p>
 *
 * <p>所有会跑枪械 Lua 脚本的入口都经过 {@link GunScriptGuard}，
 * 脚本抛异常时不会把实体 tick 带崩。</p>
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityGunOperator extends Entity implements IGunOperator, KnockBackModifier {
    @Unique
    private final LivingEntity tacz$shooter = (LivingEntity) (Object) this;
    @Unique
    private final ShooterDataHolder tacz$data = new ShooterDataHolder();
    @Unique
    private final LivingEntityDrawGun tacz$draw = new LivingEntityDrawGun(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntityAim tacz$aim = new LivingEntityAim(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntityCrawl tacz$crawl = new LivingEntityCrawl(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntityAmmoCheck tacz$ammoCheck = new LivingEntityAmmoCheck(tacz$shooter);
    @Unique
    private final LivingEntityFireSelect tacz$fireSelect = new LivingEntityFireSelect(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntityMelee tacz$melee = new LivingEntityMelee(tacz$shooter, tacz$data, tacz$draw);
    @Unique
    private final LivingEntityShoot tacz$shoot = new LivingEntityShoot(tacz$shooter, tacz$data, tacz$draw);
    @Unique
    private final LivingEntityBolt tacz$bolt = new LivingEntityBolt(tacz$data, tacz$shooter, tacz$draw, tacz$shoot);
    @Unique
    private final LivingEntityReload tacz$reload = new LivingEntityReload(tacz$shooter, tacz$data, tacz$draw, tacz$shoot);
    @Unique
    private final LivingEntityUnload tacz$unload = new LivingEntityUnload(tacz$shooter, tacz$data, tacz$draw, tacz$shoot, tacz$melee);
    @Unique
    private final LivingEntitySpeedModifier tacz$speed = new LivingEntitySpeedModifier(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntitySprint tacz$sprint = new LivingEntitySprint(tacz$shooter, tacz$data);
    @Unique
    private final LivingEntityHeat tacz$heat = new LivingEntityHeat(tacz$shooter, tacz$data);

    public MixinLivingEntityGunOperator(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public long getSynShootCoolDown() {
        return ModSyncedEntityData.SHOOT_COOL_DOWN_KEY.getValue(tacz$shooter);
    }

    @Override
    public long getSynMeleeCoolDown() {
        return ModSyncedEntityData.MELEE_COOL_DOWN_KEY.getValue(tacz$shooter);
    }

    @Override
    public long getSynDrawCoolDown() {
        return ModSyncedEntityData.DRAW_COOL_DOWN_KEY.getValue(tacz$shooter);
    }

    @Override
    public boolean getSynIsBolting() {
        return ModSyncedEntityData.IS_BOLTING_KEY.getValue(tacz$shooter);
    }

    @Override
    public ReloadState getSynReloadState() {
        return ModSyncedEntityData.RELOAD_STATE_KEY.getValue(tacz$shooter);
    }

    @Override
    public float getSynAimingProgress() {
        return ModSyncedEntityData.AIMING_PROGRESS_KEY.getValue(tacz$shooter);
    }

    @Override
    public boolean getSynIsAiming() {
        return ModSyncedEntityData.IS_AIMING_KEY.getValue(tacz$shooter);
    }

    @Override
    public float getSynSprintTime() {
        return ModSyncedEntityData.SPRINT_TIME_KEY.getValue(tacz$shooter);
    }

    @Override
    public void initialData() {
        tacz$data.initialData();
        tacz$data.setCurrentGunItem(tacz$shooter::getMainHandItem);
        AttachmentPropertyManager.postChangeEvent(tacz$shooter, tacz$shooter.getMainHandItem());
    }

    @Override
    public void draw(Supplier<ItemStack> gunItemSupplier) {
        tacz$draw.draw(gunItemSupplier);
    }

    @Override
    public void bolt() {
        tacz$runGunAction("start_bolt", () -> tacz$bolt.bolt());
    }

    @Override
    public void reload() {
        tacz$runGunAction("start_reload", () -> tacz$reload.reload());
    }

    @Override
    public void unloadAmmo() {
        tacz$runGunAction("unload_ammo", () -> tacz$unload.unloadAmmo());
    }

    @Override
    public void cancelReload() {
        tacz$runGunAction("interrupt_reload", () -> tacz$reload.cancelReload());
    }

    @Override
    public void melee() {
        tacz$runGunAction("melee", () -> tacz$melee.melee());
    }

    @Override
    public ShootResult shoot(Supplier<Float> pitch, Supplier<Float> yaw) {
        return shoot(pitch, yaw, com.tacz.guns.util.time.GunTime.nowMillis() - tacz$data.baseTimestamp);
    }

    @Override
    public ShootResult shoot(Supplier<Float> pitch, Supplier<Float> yaw, long timestamp) {
        return tacz$runGunAction("shoot", () -> tacz$shoot.shoot(pitch, yaw, timestamp), ShootResult.UNKNOWN_FAIL);
    }

    @Override
    public ShootResult shoot(Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float chargeProgress) {
        return tacz$runGunAction("shoot", () -> tacz$shoot.shoot(pitch, yaw, timestamp, chargeProgress), ShootResult.UNKNOWN_FAIL);
    }

    @Override
    public boolean needCheckAmmo() {
        return tacz$ammoCheck.needCheckAmmo();
    }

    @Override
    public boolean consumesAmmoOrNot() {
        return tacz$ammoCheck.consumesAmmoOrNot();
    }

    @Override
    public boolean getProcessedSprintStatus(boolean sprint) {
        return tacz$sprint.getProcessedSprintStatus(sprint);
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
    public void updateCacheProperty(AttachmentCacheProperty cacheProperty) {
        tacz$data.cacheProperty = cacheProperty;
    }

    @Override
    @Nullable
    public AttachmentCacheProperty getCacheProperty() {
        return tacz$data.cacheProperty;
    }

    @Override
    public ShooterDataHolder getDataHolder() {
        return tacz$data;
    }

    @Override
    public boolean nextBulletIsTracer(int tracerCountInterval) {
        tacz$data.shootCount++;
        if (tracerCountInterval == -1) {
            return false;
        }
        return tacz$data.shootCount % (tracerCountInterval + 1) == 0;
    }

    @Override
    public void fireSelect() {
        tacz$runGunAction("fire_select", () -> tacz$fireSelect.fireSelect());
    }

    @Override
    public void zoom() {
        tacz$aim.zoom();
    }

    @Unique
    private void tacz$runGunAction(String operation, Runnable action) {
        GunScriptGuard.run(tacz$data, tacz$shooter, tacz$data.currentGunId, operation, action);
    }

    @Unique
    private <T> T tacz$runGunAction(String operation, Supplier<T> action, T fallback) {
        return GunScriptGuard.run(tacz$data, tacz$shooter, tacz$data.currentGunId, operation, action, fallback);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void tacz$tickGunStates(CallbackInfo ci) {
        if (level().isClientSide()) {
            return;
        }
        ReloadState reloadState = tacz$runGunAction("tick_reload", () -> tacz$reload.tickReloadState(), new ReloadState());
        tacz$aim.tickAimingProgress();
        tacz$aim.tickSprint();
        tacz$crawl.tickCrawling();
        tacz$runGunAction("tick_bolt", tacz$bolt::tickBolt);
        tacz$runGunAction("tick_melee", tacz$melee::scheduleTickMelee);
        tacz$speed.updateSpeedModifier();
        tacz$runGunAction("tick_heat", tacz$heat::tickHeat);
        // 脚本可能中止了换弹，不能同步本 tick 较早取得的旧结果。
        if (!tacz$data.reloadStateType.isReloading()) {
            reloadState = new ReloadState();
        }
        tacz$shooter.setSprinting(getProcessedSprintStatus(tacz$shooter.isSprinting()));
        ModSyncedEntityData.SHOOT_COOL_DOWN_KEY.setValue(tacz$shooter,
                tacz$runGunAction("shoot_cooldown", () -> tacz$shoot.getShootCoolDown(), 0L));
        ModSyncedEntityData.MELEE_COOL_DOWN_KEY.setValue(tacz$shooter, tacz$melee.getMeleeCoolDown());
        ModSyncedEntityData.DRAW_COOL_DOWN_KEY.setValue(tacz$shooter, tacz$draw.getDrawCoolDown());
        ModSyncedEntityData.IS_BOLTING_KEY.setValue(tacz$shooter, tacz$data.isBolting);
        ModSyncedEntityData.RELOAD_STATE_KEY.setValue(tacz$shooter, reloadState);
        ModSyncedEntityData.AIMING_PROGRESS_KEY.setValue(tacz$shooter, tacz$data.aimingProgress);
        ModSyncedEntityData.IS_AIMING_KEY.setValue(tacz$shooter, tacz$data.isAiming);
        ModSyncedEntityData.SPRINT_TIME_KEY.setValue(tacz$shooter, tacz$data.sprintTimeS);
    }

    @Override
    public void resetKnockBackStrength() {
        tacz$data.knockbackStrength = -1;
    }

    @Override
    public double getKnockBackStrength() {
        return tacz$data.knockbackStrength;
    }

    @Override
    public void setKnockBackStrength(double strength) {
        tacz$data.knockbackStrength = strength;
    }
}
