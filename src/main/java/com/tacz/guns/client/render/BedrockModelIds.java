package com.tacz.guns.client.render;

import com.tacz.guns.fabric.port.StackData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 物品到 bedrock 模型的映射。
 *
 * <p>1.20.1 里模型 id 存在物品 NBT 的 {@code GunId} / {@code BlockId} 上，
 * 由各自的渲染器读取。这里统一成一个入口：先看 {@code BedrockModel} 标签，
 * 再回落到注册名同名模型，最后用调用方给的默认值。</p>
 */
public final class BedrockModelIds {
    public static final String TAG = "BedrockModel";

    private BedrockModelIds() {
    }

    public static Identifier of(ItemStack stack, Identifier fallback) {
        CompoundTag tag = StackData.getTag(stack);
        if (tag != null) {
            String explicit = tag.getStringOr(TAG, "");
            if (!explicit.isEmpty()) {
                Identifier parsed = Identifier.tryParse(explicit);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        Identifier registryName = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (registryName != null) {
            return Identifier.fromNamespaceAndPath(registryName.getNamespace(), registryName.getPath());
        }
        return fallback;
    }
}
