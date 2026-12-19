package com.tacz.guns.client.gui.overlay;

import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * 手持枪械时的弹药显示。
 *
 * <p>右下角两段数字：弹匣内 {@code 当前} 与备弹 {@code /总数}，空仓时数字变红。
 * 只在主手是枪、且没有打开任何界面时显示。</p>
 */
public final class GunHudOverlay implements HudElement {
    private static final int MARGIN_RIGHT = 16;
    private static final int MARGIN_BOTTOM = 30;
    private static final int COLOR_NORMAL = 0xFFE8E8E8;
    private static final int COLOR_EMPTY = 0xFFFF5555;

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !com.tacz.guns.config.client.RenderConfig.GUN_HUD_ENABLE.get()) {
            return;
        }
        ItemStack stack = minecraft.player.getMainHandItem();
        if (!(stack.getItem() instanceof IGun gun)) {
            return;
        }
        int inMag = gun.getCurrentAmmoCount(stack);
        int reserve = ClientAmmoCount.get(minecraft.player, stack, gun);
        String text = inMag + " / " + (reserve >= ClientAmmoCount.MAX_DISPLAY_COUNT ? "∞" : String.valueOf(reserve));
        Font font = minecraft.font;
        int width = font.width(text);
        int x = graphics.guiWidth() - width - MARGIN_RIGHT;
        int y = graphics.guiHeight() - MARGIN_BOTTOM;
        graphics.text(font, text, x, y, inMag <= 0 ? COLOR_EMPTY : COLOR_NORMAL, true);
        // 枪名显示在弹药数字上方（对应上游 HUD 的枪械名称行）。
        String gunName = stack.getHoverName().getString();
        graphics.text(font, gunName, x + width - font.width(gunName), y - 11, 0xFFB0B0B0, true);
    }

    /** 弹药 HUD 的注册入口。 */
    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "gun_ammo"),
                new GunHudOverlay());
    }
}
