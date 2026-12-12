package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.registry.DeferredRegister;
import com.tacz.guns.fabric.registry.RegistryEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * 移植自 1.20.1。改动只有注册器的来源：
 * {@code DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, ...)} → {@code BuiltInRegistries.SOUND_EVENT}。
 */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, GunMod.MOD_ID);

    public static final RegistryEntry<SoundEvent> GUN = SOUNDS.register("gun",
            () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "gun")));
    public static final RegistryEntry<SoundEvent> TARGET_HIT = SOUNDS.register("target_block_hit",
            () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "target_block_hit")));

    private ModSounds() {
    }
}
