package com.tacz.guns.advancement;

import com.mojang.serialization.Codec;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

/**
 * 枪械改装进度触发器 {@code tacz:gun_refit}（无额外条件字段）。
 */
public class GunRefitTrigger extends SimpleCriterionTrigger<GunRefitTrigger.TriggerInstance> {
    public static final GunRefitTrigger INSTANCE = new GunRefitTrigger();
    public static final Identifier ID = Identifier.fromNamespaceAndPath("tacz", "gun_refit");

    public static void register() {
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, ID, INSTANCE);
    }

    public void trigger(ServerPlayer player, ItemStack before, ItemStack after) {
        if (!ItemStack.matches(before, after)) {
            this.trigger(player, instance -> true);
        }
    }

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public record TriggerInstance() implements SimpleCriterionTrigger.SimpleInstance {
        public static final TriggerInstance INSTANCE = new TriggerInstance();
        public static final Codec<TriggerInstance> CODEC = CompoundTag.CODEC.xmap(
                tag -> INSTANCE, instance -> new CompoundTag());

        @Override
        public Optional<Holder<LootItemCondition>> player() {
            return Optional.empty();
        }
    }
}