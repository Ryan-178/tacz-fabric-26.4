package com.tacz.guns.advancement;

import com.mojang.serialization.Codec;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

/**
 * 靶子命中进度触发器 {@code tacz:target_hit}。
 *
 * <p>26.4 的触发器改为注册到 {@code BuiltInRegistries.TRIGGER_TYPES}，条件实例实现
 * {@link SimpleCriterionTrigger.SimpleInstance}（仅需给出可选的 player 战利品条件）。
 * 条件 JSON 形如 {@code {"distance": {"min": 128}}}，单位与上游一致为格。</p>
 */
public class TargetHitTrigger extends SimpleCriterionTrigger<TargetHitTrigger.TriggerInstance> {
    public static final TargetHitTrigger INSTANCE = new TargetHitTrigger();
    public static final Identifier ID = Identifier.fromNamespaceAndPath("tacz", "target_hit");

    public static void register() {
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, ID, INSTANCE);
    }

    public void trigger(ServerPlayer player, double distance) {
        this.trigger(player, instance -> instance.matches(distance));
    }

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public record TriggerInstance(double min, double max) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = CompoundTag.CODEC.xmap(
                TargetHitTrigger::fromTag,
                TriggerInstance::toTag);

        public boolean matches(double distance) {
            return distance >= this.min && distance <= this.max;
        }

        @Override
        public Optional<Holder<LootItemCondition>> player() {
            return Optional.empty();
        }

        public CompoundTag toTag() {
            CompoundTag root = new CompoundTag();
            if (this.min != Double.NEGATIVE_INFINITY || this.max != Double.POSITIVE_INFINITY) {
                CompoundTag range = new CompoundTag();
                if (this.min != Double.NEGATIVE_INFINITY) {
                    range.putDouble("min", this.min);
                }
                if (this.max != Double.POSITIVE_INFINITY) {
                    range.putDouble("max", this.max);
                }
                root.put("distance", range);
            }
            return root;
        }
    }

    private static TriggerInstance fromTag(CompoundTag root) {
        double min = Double.NEGATIVE_INFINITY;
        double max = Double.POSITIVE_INFINITY;
        CompoundTag range = root.getCompoundOrEmpty("distance");
        if (range.contains("min")) {
            min = range.getDoubleOr("min", min);
        }
        if (range.contains("max")) {
            max = range.getDoubleOr("max", max);
        }
        return new TriggerInstance(min, max);
    }
}