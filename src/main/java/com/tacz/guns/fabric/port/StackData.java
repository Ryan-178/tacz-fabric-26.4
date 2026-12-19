package com.tacz.guns.fabric.port;

import com.tacz.guns.GunMod;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 26.4 上替代 {@code ItemStack#getOrCreateTag()} / {@code #getTag()} / {@code #setTag()} 的替身。
 *
 * <p><b>为什么必须有这一层：</b>1.20.1 的 TACZ 把枪械的一切（枪 id、弹匣、配件、开火模式、等级…）
 * 都塞在 {@code ItemStack} 的 {@code CompoundTag} 里，全工程有 100+ 处 {@code getOrCreateTag()}。
 * 26.4 的物品数据是注册式 {@code DataComponentType}，{@code ItemStack} 上已经没有“通用 NBT”这个概念了。
 * 与其把 100+ 处调用点全部改成组件读写（会同时改掉语义和大量序列化代码），
 * 这里注册**一个** {@code CompoundTag} 组件，让老代码的读写习惯原样成立。</p>
 *
 * <p><b>与 Forge 的差别（重要）：</b></p>
 * <ul>
 *   <li>组件是<b>类型化</b>的：它只对“真的带了 {@code tacz:gun_data} 组件”的物品存在，
 *       而 1.20.1 里任何物品都能挂 NBT。所以 {@link #hasTag} 的判断语义从“有没有 NBT”
 *       变成“有没有这个组件”，调用点在“给非枪物品写数据”的地方要留意。</li>
 *   <li>组件是有 codec 的，所以数据<b>会随物品存档/网络同步</b>，和 1.20.1 的 NBT 一致。</li>
 *   <li>组件是值语义的容器，我们在 {@link #getOrCreateTag} 里返回的是同一个 {@code CompoundTag} 实例，
 *       原地修改（{@code tag.putInt(...)}）依然有效——但改完不需要再 {@code set} 回去（引用共享），
 *       这一点和 {@code getOrCreateTag()} 完全一致。</li>
 * </ul>
 */
public final class StackData {
    /** 组件 id：{@code tacz:gun_data}，落盘与联网都用它。 */
    public static final DataComponentType<CompoundTag> GUN_DATA = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "gun_data"),
            DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .build());

    private StackData() {
    }

    /** 触发类初始化（组件注册发生在 static 块里，必须被显式调到）。 */
    public static void init() {
        GunDataPredicate.register();
        GunMod.LOGGER.debug("[TACZ] StackData 组件已注册: {}", GUN_DATA);
    }

    /** 等价于 1.20.1 的 {@code ItemStack#getOrCreateTag()}。 */
    public static CompoundTag getOrCreateTag(ItemStack stack) {
        CompoundTag tag = stack.get(GUN_DATA);
        if (tag == null) {
            tag = new CompoundTag();
            stack.set(GUN_DATA, tag);
        }
        return tag;
    }

    /** 等价于 {@code ItemStack#getTag()}，没有则为 null。 */
    public static CompoundTag getTag(ItemStack stack) {
        return stack.get(GUN_DATA);
    }

    /** 等价于 {@code ItemStack#hasTag()}。 */
    public static boolean hasTag(ItemStack stack) {
        return stack.has(GUN_DATA);
    }

    /** 等价于 {@code ItemStack#setTag(CompoundTag)}。 */
    public static void setTag(ItemStack stack, CompoundTag tag) {
        stack.set(GUN_DATA, tag);
    }

    /** 等价于 {@code ItemStack#removeTagKey} 之外的“整块清空”。 */
    public static void removeTag(ItemStack stack) {
        stack.remove(GUN_DATA);
    }
}
