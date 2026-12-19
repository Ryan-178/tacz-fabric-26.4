package com.tacz.guns.fabric.port;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.predicates.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;

/**
 * 供进度/战利品表 JSON 使用的 {@code tacz:gun_data} 数据组件谓词。
 *
 * <p>26.4 的物品谓词（{@code ItemPredicate}）通过 {@code predicates} 字段引用带注册表的组件谓词类型，
 * 而不是 1.20.1 的 {@code "nbt": "{...}"} 字符串。这里把旧 NBT 判断语义原样搬过来：
 * 期望的 CompoundTag 是实际组件值的<b>子集</b>匹配（对象递归子集，空复合标签仅要求键存在）。</p>
 */
public record GunDataPredicate(CompoundTag expected) implements DataComponentPredicate {
    public static final Codec<GunDataPredicate> CODEC =
            CompoundTag.CODEC.xmap(GunDataPredicate::new, GunDataPredicate::expected);

    public static DataComponentPredicate.Type<GunDataPredicate> TYPE;

    public static void register() {
        if (TYPE == null) {
            TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_PREDICATE_TYPE,
                    Identifier.fromNamespaceAndPath("tacz", "gun_data"),
                    new DataComponentPredicate.ConcreteType<>(CODEC));
            com.tacz.guns.GunMod.LOGGER.debug("[TACZ] 已注册组件谓词类型 tacz:gun_data");
        }
    }

    @Override
    public boolean matches(DataComponentGetter getter) {
        CompoundTag actual = getter.get(StackData.GUN_DATA);
        return actual != null && isSubset(expected, actual);
    }

    private static boolean isSubset(CompoundTag expected, CompoundTag actual) {
        for (var entry : expected.entrySet()) {
            Tag actualValue = actual.get(entry.getKey());
            if (actualValue == null) {
                return false;
            }
            Tag expectedValue = entry.getValue();
            if (expectedValue instanceof CompoundTag expectedCompound) {
                if (!(actualValue instanceof CompoundTag actualCompound)) {
                    return false;
                }
                if (!expectedCompound.keySet().isEmpty() && !isSubset(expectedCompound, actualCompound)) {
                    return false;
                }
            } else if (!expectedValue.equals(actualValue)) {
                return false;
            }
        }
        return true;
    }
}