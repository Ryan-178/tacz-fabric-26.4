package com.tacz.guns.client.gui.toast;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 枪械升级 Toast：显示枪械图标、升级等级与枪名。 */
public final class GunLevelUpToast implements Toast {
    private static final long DISPLAY_TIME = 3500L;
    private final int level;
    private final ItemStack gun;
    private long lastChanged;
    private boolean changed = true;
    private Visibility visibility = Visibility.SHOW;

    public GunLevelUpToast(int level, ItemStack gun) {
        this.level = level;
        this.gun = gun == null ? ItemStack.EMPTY : gun.copy();
    }

    @Override
    public Visibility getWantedVisibility() {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long time) {
        if (this.changed) {
            this.lastChanged = time;
            this.changed = false;
        } else if (time - this.lastChanged >= DISPLAY_TIME) {
            this.visibility = Visibility.HIDE;
        }
    }

    @Override
    public int width() {
        return 180;
    }

    @Override
    public int height() {
        return 36;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long time) {
        int w = width();
        int h = height();
        graphics.fill(0, 0, w, h, 0xE0202020);
        graphics.fill(0, 0, w, 2, 0xFFFFC83D);
        graphics.fill(0, h - 2, w, h, 0xFFFFC83D);
        graphics.fill(0, 0, 2, h, 0xFFFFC83D);
        graphics.fill(w - 2, 0, w, h, 0xFFFFC83D);
        if (!gun.isEmpty()) {
            graphics.item(gun, 9, 10);
        }
        graphics.text(font, Component.translatable("toast.tacz.gun_level_up"), 32, 7, 0xFFFFD166, false);
        String name = gun.isEmpty() ? "" : gun.getHoverName().getString();
        graphics.text(font, Component.literal("Lv." + level + (name.isEmpty() ? "" : "  " + name)),
                32, 19, 0xFFE8E8E8, false);
    }

    @Override
    public Object getToken() {
        return "tacz_gun_level_up";
    }
}
