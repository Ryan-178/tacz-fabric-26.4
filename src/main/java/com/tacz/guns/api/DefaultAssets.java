package com.tacz.guns.api;

import com.tacz.guns.GunMod;
import net.minecraft.resources.Identifier;

/**
 * 移植自 1.20.1：{@code ResourceLocation} → {@code Identifier}，
 * 其余常量的语义完全保持不变（枪包依赖这些 id）。
 */
public final class DefaultAssets {
    public static final Identifier DEFAULT_GUN_DISPLAY_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "default");
    public static final Identifier EMPTY_GUN_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "empty");

    public static final Identifier DEFAULT_AMMO_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "762x39");
    public static final Identifier EMPTY_AMMO_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "empty");

    public static final Identifier DEFAULT_BLOCK_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "gun_smith_table");
    public static final Identifier EMPTY_BLOCK_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "empty");

    public static final Identifier DEFAULT_ATTACHMENT_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "sight_sro_dot");
    public static final Identifier EMPTY_ATTACHMENT_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "empty");

    public static final Identifier DEFAULT_ATTACHMENT_SKIN_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "sight_sro_dot_blue");
    public static final Identifier EMPTY_ATTACHMENT_SKIN_ID = Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "empty");

    public static boolean isEmptyAttachmentId(Identifier attachmentId) {
        return EMPTY_ATTACHMENT_ID.equals(attachmentId);
    }

    private DefaultAssets() {
    }
}
