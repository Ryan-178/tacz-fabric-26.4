package com.tacz.guns.client.gui.overlay;

import com.tacz.guns.api.item.IGun;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * 持枪时的枪械准星。
 *
 * <p>原版准星是一个按移动/攻击动态张开的十字，对枪来说太粗也太晃；这里在原版准星之上
 * 叠一个固定的细十字，开镜时自动收成一个点。</p>
 */
public final class GunCrosshairOverlay implements HudElement {
    private static final int COLOR = 0xE6FFFFFF;
    private static final int ARM = 6;
    private static final int THICKNESS = 1;

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        ItemStack stack = minecraft.player.getMainHandItem();
        if (!(stack.getItem() instanceof IGun)) {
            return;
        }
        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;
        // 右键按住即瞄准（与射击时的瞄准判定一致）。
        boolean aiming = minecraft.options.keyUse.isDown() && minecraft.mouseHandler.isMouseGrabbed();
        if (aiming) {
            // 开镜：中心一个点。
            graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, COLOR);
            return;
        }
        // 腰射：四段短十字，中间留 3 像素空隙。
        graphics.fill(cx - ARM, cy, cx - 3, cy + THICKNESS, COLOR);
        graphics.fill(cx + 3, cy, cx + ARM, cy + THICKNESS, COLOR);
        graphics.fill(cx, cy - ARM, cx + THICKNESS, cy - 3, COLOR);
        graphics.fill(cx, cy + 3, cx + THICKNESS, cy + ARM, COLOR);
    }

    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "gun_crosshair"),
                new GunCrosshairOverlay());
    }
}
