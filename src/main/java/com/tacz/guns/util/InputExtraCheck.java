package com.tacz.guns.util;

import net.minecraft.client.Minecraft;

public final class InputExtraCheck {
    private InputExtraCheck() {
    }

    /** 26.4 的 Minecraft 没有 getOverlay()/screen 公开字段，改用窗口与鼠标捕获状态判断。 */
    public static boolean isInGame() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.mouseHandler.isMouseGrabbed()) {
            return false;
        }
        return mc.isWindowActive();
    }
}
