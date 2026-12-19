package com.tacz.guns.api.item.nbt;

import com.tacz.guns.fabric.port.StackData;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.client.resource.index.ClientAttachmentVariantIndex;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;

public interface GunItemDataAccessor extends IGun {
    String GUN_ID_TAG = "GunId";
    String GUN_FIRE_MODE_TAG = "GunFireMode";
    String GUN_HAS_BULLET_IN_BARREL = "HasBulletInBarrel";
    String GUN_CURRENT_AMMO_COUNT_TAG = "GunCurrentAmmoCount";
    String GUN_ATTACHMENT_BASE = "Attachment";
    String GUN_EXP_TAG = "GunLevelExp";
    String GUN_DUMMY_AMMO = "DummyAmmo";
    String GUN_MAX_DUMMY_AMMO = "MaxDummyAmmo";
    String GUN_ATTACHMENT_LOCK = "AttachmentLock";
    String GUN_DISPLAY_ID_TAG = "GunDisplayId";
    String LASER_COLOR_TAG = "LaserColor";
    String GUN_OVERHEAT_TAG = "HeatAmount";
    String GUN_OVERHEAT_LOCK_TAG = "OverHeated";

    @Override
    default boolean useDummyAmmo(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        return nbt.contains(GUN_DUMMY_AMMO);
    }

    @Override
    default int getDummyAmmoAmount(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        return Math.max(0, nbt.getIntOr(GUN_DUMMY_AMMO, 0));
    }

    @Override
    default void setDummyAmmoAmount(ItemStack gun, int amount) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putInt(GUN_DUMMY_AMMO, Math.max(amount, 0));
    }

    @Override
    default void addDummyAmmoAmount(ItemStack gun, int amount) {
        if (!useDummyAmmo(gun)) {
            return;
        }
        int maxDummyAmmo = Integer.MAX_VALUE;
        if (hasMaxDummyAmmo(gun)) {
            maxDummyAmmo = getMaxDummyAmmoAmount(gun);
        }
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        long updatedAmount = Math.min((long) getDummyAmmoAmount(gun) + amount, maxDummyAmmo);
        nbt.putInt(GUN_DUMMY_AMMO, (int) Math.max(updatedAmount, 0));
    }

    @Override
    default boolean hasMaxDummyAmmo(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        return nbt.contains(GUN_MAX_DUMMY_AMMO);
    }

    @Override
    default int getMaxDummyAmmoAmount(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        return Math.max(0, nbt.getIntOr(GUN_MAX_DUMMY_AMMO, 0));
    }

    @Override
    default void setMaxDummyAmmoAmount(ItemStack gun, int amount) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putInt(GUN_MAX_DUMMY_AMMO, Math.max(amount, 0));
    }

    @Override
    default boolean hasAttachmentLock(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_ATTACHMENT_LOCK)) {
            return nbt.getBooleanOr(GUN_ATTACHMENT_LOCK, false);
        }
        return false;
    }

    @Override
    default void setAttachmentLock(ItemStack gun, boolean lock) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putBoolean(GUN_ATTACHMENT_LOCK, lock);
    }

    @Override
    @Nonnull
    default Identifier getGunId(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_ID_TAG)) {
            Identifier gunId = Identifier.tryParse(nbt.getStringOr(GUN_ID_TAG, ""));
            return Objects.requireNonNullElse(gunId, DefaultAssets.EMPTY_GUN_ID);
        }
        return DefaultAssets.EMPTY_GUN_ID;
    }

    @Override
    default void setGunId(ItemStack gun, @Nullable Identifier gunId) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (gunId != null) {
            nbt.putString(GUN_ID_TAG, gunId.toString());
        }
    }

    @Override
    @NotNull
    default Identifier getGunDisplayId(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_DISPLAY_ID_TAG)) {
            Identifier gunDisplayId = Identifier.tryParse(nbt.getStringOr(GUN_DISPLAY_ID_TAG, ""));
            return Objects.requireNonNullElse(gunDisplayId, DefaultAssets.DEFAULT_GUN_DISPLAY_ID);
        }
        return DefaultAssets.DEFAULT_GUN_DISPLAY_ID;
    }

    @Override
    default void setGunDisplayId(ItemStack gun, Identifier displayId) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (displayId != null) {
            nbt.putString(GUN_DISPLAY_ID_TAG, displayId.toString());
        }
    }

    @Override
    default int getLevel(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_EXP_TAG)) {
            return getLevel(nbt.getIntOr(GUN_EXP_TAG, 0));
        }
        return 0;
    }

    @Override
    default int getExp(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_EXP_TAG)) {
            return nbt.getIntOr(GUN_EXP_TAG, 0);
        }
        return 0;
    }

    @Override
    default int getExpToNextLevel(ItemStack gun) {
        int exp = getExp(gun);
        int level = getLevel(exp);
        if (level >= getMaxLevel()) {
            return 0;
        }
        int nextLevelExp = getExp(level + 1);
        return nextLevelExp - exp;
    }

    @Override
    default int getExpCurrentLevel(ItemStack gun) {
        int exp = getExp(gun);
        int level = getLevel(exp);
        if (level <= 0) {
            return exp;
        } else {
            return exp - getExp(level - 1);
        }
    }

    @Override
    default FireMode getFireMode(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_FIRE_MODE_TAG)) {
            return FireMode.fromName(nbt.getStringOr(GUN_FIRE_MODE_TAG, ""));
        }
        return FireMode.UNKNOWN;
    }

    @Override
    default void setFireMode(ItemStack gun, @Nullable FireMode fireMode) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (fireMode != null) {
            nbt.putString(GUN_FIRE_MODE_TAG, fireMode.name());
            return;
        }
        nbt.putString(GUN_FIRE_MODE_TAG, FireMode.UNKNOWN.name());
    }

    @Override
    default int getCurrentAmmoCount(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_CURRENT_AMMO_COUNT_TAG)) {
            return nbt.getIntOr(GUN_CURRENT_AMMO_COUNT_TAG, 0);
        }
        return 0;
    }

    @Override
    default void setCurrentAmmoCount(ItemStack gun, int ammoCount) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putInt(GUN_CURRENT_AMMO_COUNT_TAG, Math.max(ammoCount, 0));
    }

    @Override
    default void reduceCurrentAmmoCount(ItemStack gun) {
        // 只在不使用背包直读的情况下减少 AmmoCount
        if (!useInventoryAmmo(gun)) {
            setCurrentAmmoCount(gun, getCurrentAmmoCount(gun) - 1);
        }
    }

    @Override
    @Nullable
    default CompoundTag getAttachmentTag(ItemStack gun, AttachmentType type) {
        if (!allowAttachmentType(gun, type)) {
            return null;
        }
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        String key = GUN_ATTACHMENT_BASE + type.name();
        if (nbt.contains(key)) {
            CompoundTag allItemStackTag = nbt.getCompound(key).orElseGet(net.minecraft.nbt.CompoundTag::new);
            if (allItemStackTag.contains("tag")) {
                return allItemStackTag.getCompoundOrEmpty("tag");
            }
        }
        return null;
    }

    @Override
    @NotNull
    default ItemStack getBuiltinAttachment(ItemStack gun, AttachmentType type) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) {
            return ItemStack.EMPTY;
        }
        CommonGunIndex index = TimelessAPI.getCommonGunIndex(iGun.getGunId(gun)).orElse(null);
        if (index != null){
            var builtin = index.getGunData().getBuiltInAttachments();
            if (builtin.containsKey(type)) {
                Identifier attachmentId = builtin.get(type).getDisplayAttachment();
                if (attachmentId != null) {
                    return AttachmentItemBuilder.create().setId(attachmentId).build();
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    @Nonnull
    default ItemStack getAttachment(ItemStack gun, AttachmentType type) {
        if (!allowAttachmentType(gun, type)) {
            return ItemStack.EMPTY;
        }
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        String key = GUN_ATTACHMENT_BASE + type.name();
        if (nbt.contains(key)) {
            return com.tacz.guns.util.ItemStackNbt.load(nbt.getCompound(key).orElseGet(net.minecraft.nbt.CompoundTag::new));
        }
        return ItemStack.EMPTY;
    }

    @Override
    @NotNull
    default Identifier getBuiltInAttachmentId(ItemStack gun, AttachmentType type) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) {
            return DefaultAssets.EMPTY_ATTACHMENT_ID;
        }
        CommonGunIndex index = TimelessAPI.getCommonGunIndex(iGun.getGunId(gun)).orElse(null);
        if (index != null){
            var builtin = index.getGunData().getBuiltInAttachments();
            if (builtin.containsKey(type)) {
                Identifier attachmentId = builtin.get(type).getDisplayAttachment();
                if (attachmentId != null) {
                    return attachmentId;
                }
            }
        }
        return DefaultAssets.EMPTY_ATTACHMENT_ID;
    }

    @Override
    @Nonnull
    default Identifier getAttachmentId(ItemStack gun, AttachmentType type) {
        CompoundTag attachmentTag = this.getAttachmentTag(gun, type);
        if (attachmentTag != null) {
            return AttachmentItemDataAccessor.getAttachmentIdFromTag(attachmentTag);
        }
        return DefaultAssets.EMPTY_ATTACHMENT_ID;
    }

    @Override
    default void installAttachment(@Nonnull ItemStack gun, @Nonnull ItemStack attachment) {
        if (!allowAttachment(gun, attachment)) {
            return;
        }
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
        if (iAttachment == null) {
            return;
        }
        AttachmentType attachmentType = iAttachment.getType(attachment);
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        String key = GUN_ATTACHMENT_BASE + attachmentType.name();
        CompoundTag attachmentTag = new CompoundTag();
        com.tacz.guns.util.ItemStackNbt.write(attachment, attachmentTag);
        nbt.put(key, attachmentTag);
    }

    @Override
    default void unloadAttachment(@Nonnull ItemStack gun, AttachmentType type) {
        if (!allowAttachmentType(gun, type)) {
            return;
        }
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        String key = GUN_ATTACHMENT_BASE + type.name();
        CompoundTag attachmentTag = new CompoundTag();
        com.tacz.guns.util.ItemStackNbt.write(ItemStack.EMPTY, attachmentTag);
        nbt.put(key, attachmentTag);
    }

    @Override
    default float getAimingZoom(ItemStack gunItem) {
        float zoom = 1;
        Identifier scopeId = this.getAttachmentId(gunItem, AttachmentType.SCOPE);
        boolean builtin = false;
        if (scopeId.equals(DefaultAssets.EMPTY_ATTACHMENT_ID)) {
            scopeId = getBuiltInAttachmentId(gunItem, AttachmentType.SCOPE);
            builtin = true;
        }
        if (!DefaultAssets.isEmptyAttachmentId(scopeId)) {
            CompoundTag attachmentTag = this.getAttachmentTag(gunItem, AttachmentType.SCOPE);
            int zoomNumber = builtin ? 0 : AttachmentItemDataAccessor.getZoomNumberFromTag(attachmentTag);
            Identifier resolvedScopeId = scopeId;
            float[] zooms = TimelessAPI.getClientAttachmentVariantIndex(getAttachment(gunItem, AttachmentType.SCOPE))
                    .map(ClientAttachmentVariantIndex::getZoom)
                    .orElseGet(() -> TimelessAPI.getClientAttachmentIndex(resolvedScopeId).map(ClientAttachmentIndex::getZoom).orElse(null));
            if (zooms != null && zooms.length > 0) {
                // 空数组会让取模抛 ArithmeticException；配置写错时退回 1 倍。
                zoom = zooms[Math.floorMod(zoomNumber, zooms.length)];
            }
        } else {
            zoom = TimelessAPI.getGunDisplay(gunItem).map(GunDisplayInstance::getIronZoom).orElse(1f);
        }
        return zoom;
    }

    @Override
    default boolean hasBulletInBarrel(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (nbt.contains(GUN_HAS_BULLET_IN_BARREL)) {
            return nbt.getBooleanOr(GUN_HAS_BULLET_IN_BARREL, false);
        }
        return false;
    }

    @Override
    default void setBulletInBarrel(ItemStack gun, boolean bulletInBarrel) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putBoolean(GUN_HAS_BULLET_IN_BARREL, bulletInBarrel);
    }

    @Override
    default boolean hasCustomLaserColor(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        return nbt.contains(LASER_COLOR_TAG);
    }

    @Override
    default int getLaserColor(ItemStack gun) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        if (!hasCustomLaserColor(gun)) {
            return 0xFF0000;
        }
        return nbt.getIntOr(LASER_COLOR_TAG, 0);
    }

    @Override
    default void setLaserColor(ItemStack gun, int color) {
        CompoundTag nbt = StackData.getOrCreateTag(gun);
        nbt.putInt(LASER_COLOR_TAG, color);
    }

    /**
     * Heat Data
     */
    @Override
    default boolean hasHeatData(ItemStack gun) {
        return StackData.getOrCreateTag(gun).contains(GUN_OVERHEAT_TAG);
    }

    @Override
    default boolean isOverheatLocked(ItemStack gun) {
        return StackData.getOrCreateTag(gun).getBooleanOr(GUN_OVERHEAT_LOCK_TAG, false);
    }

    @Override
    default void setOverheatLocked(ItemStack gun, boolean locked) {
        StackData.getOrCreateTag(gun).putBoolean(GUN_OVERHEAT_LOCK_TAG, locked);
    }

    @Override
    default float getHeatAmount(ItemStack gun) {
        if(hasHeatData(gun)) return StackData.getOrCreateTag(gun).getFloatOr(GUN_OVERHEAT_TAG, 0.0F);
        return 0f;
    }

    @Override
    default void setHeatAmount(ItemStack gun, float amount) {
        StackData.getOrCreateTag(gun).putFloat(GUN_OVERHEAT_TAG, amount >= 0 ? amount : 0f);
    }

    @Override
    default float lerpRPM(ItemStack gun) {
        return TimelessAPI.getCommonGunIndex(getGunId(gun))
                .map(index -> index.getGunData().getHeatData())
                .map(heatData -> {
                    float heatPercentage = (getHeatAmount(gun) / heatData.getHeatMax());
                    return Mth.lerp(heatPercentage, heatData.getMinRpmMod(), heatData.getMaxRpmMod());
                }).orElse(1f);
    }

    @Override
    default float lerpInaccuracy(ItemStack gun) {
        return TimelessAPI.getCommonGunIndex(getGunId(gun))
                .map(index -> index.getGunData().getHeatData())
                .map(heatData -> {
                    float heatPercentage = (getHeatAmount(gun) / heatData.getHeatMax());
                    return Mth.lerp(heatPercentage, heatData.getMinInaccuracy(), heatData.getMaxInaccuracy());
                }).orElse(1f);
    }
}
