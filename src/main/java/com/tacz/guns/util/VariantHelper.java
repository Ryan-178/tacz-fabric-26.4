package com.tacz.guns.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class VariantHelper {
    private static final String VARIANT_TAG = "Variant";

    private VariantHelper() {
    }

    public static void setVariant(ItemStack attachment, Identifier variantId) {
        if (attachment.isEmpty() || variantId == null) {
            return;
        }
        attachment.getOrCreateTag().putString(VARIANT_TAG, variantId.toString());
    }

    @Nullable
    public static Identifier getVariant(ItemStack attachment) {
        if (attachment.isEmpty()) {
            return null;
        }
        CompoundTag tag = attachment.getTag();
        if (tag == null || !tag.contains(VARIANT_TAG, Tag.TAG_STRING)) {
            return null;
        }
        return Identifier.tryParse(tag.getStringOr(VARIANT_TAG, ""));
    }

    public static boolean hasVariant(ItemStack attachment) {
        return getVariant(attachment) != null;
    }

    public static void removeVariant(ItemStack attachment) {
        if (attachment.isEmpty()) {
            return;
        }
        CompoundTag tag = attachment.getTag();
        if (tag != null) {
            tag.remove(VARIANT_TAG);
        }
    }
}
