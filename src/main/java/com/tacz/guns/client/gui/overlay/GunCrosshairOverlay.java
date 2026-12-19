package com.tacz.guns.client.gui.overlay;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.util.time.GunTime;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 持枪时的准星与命中反馈（替换原版准星 HUD 元素）。
 *
 * <p>对应上游 1.20.1 的 {@code RenderCrosshairEvent} + {@code ClientHitMark}：</p>
 * <ul>
 *   <li><b>不持枪</b>（或旁观模式、隐藏 HUD）：原样交给原版准星元素，什么也不改；</li>
 *   <li><b>持枪</b>：原版十字不再画，换成自己的一套——四段细十字随开火/移动张开、
 *       开镜收成中心一点；换弹中、开镜进度 &gt; 0.9 且枪包没有 {@code show_crosshair} 时隐藏；</li>
 *   <li><b>命中/击杀标记</b>：屏幕中心四段斜线组成的 X，命中闪 300ms（爆头/击杀变红），
 *       击杀时整体再向外弹开几像素；不受准星隐藏条件影响（换弹时命中照样有反馈）。</li>
 * </ul>
 */
public final class GunCrosshairOverlay implements HudElement {
    private static final int COLOR = 0xE6FFFFFF;
    private static final int ARM = 5;
    private static final int BASE_GAP = 3;

    /** 被替换掉的原版准星元素。非持枪状态原样调用它。 */
    private final HudElement vanilla;

    public GunCrosshairOverlay(HudElement vanilla) {
        this.vanilla = vanilla;
    }

    @Override
    public void update(net.minecraft.client.DeltaTracker deltaTracker) {
        vanilla.update(deltaTracker);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gui.hud.isHidden()) {
            vanilla.extractRenderState(graphics);
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (IGun.getIGunOrNull(stack) == null || player.isSpectator()) {
            vanilla.extractRenderState(graphics);
            return;
        }

        // 持枪后原版准星完全由我们接管。
        float seconds = Math.max(0.0F, Math.min(0.1F, graphics.deltaTracker().getRealtimeDeltaTicks() / 20.0F));
        ClientHitFeedback.tick(seconds);
        drawHitMarker(graphics);

        if (!minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        IGunOperator operator = IGunOperator.fromLivingEntity(player);
        if (operator.getSynReloadState().getStateType().isReloading()) {
            return;
        }
        float aiming = operator.getSynAimingProgress();
        GunDisplayInstance display = TimelessAPI.getGunDisplay(stack).orElse(null);
        if (aiming > 0.9F && (display == null || !display.isShowCrosshair())) {
            return;
        }

        int cx = graphics.guiWidth() / 2;
        int cy = graphics.guiHeight() / 2;
        if (aiming > 0.9F) {
            // 枪包强制开镜显示准星：只画中心一点。
            graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, COLOR);
            return;
        }
        int gap = BASE_GAP + Math.round(ClientHitFeedback.getSpread(aiming));
        com.tacz.guns.client.renderer.crosshair.CrosshairType type = com.tacz.guns.config.client.RenderConfig.CROSSHAIR_TYPE.get();
        switch (type) {
            case DOT -> {
                graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, COLOR);
            }
            case T_SHAPE -> {
                graphics.fill(cx - gap - ARM, cy, cx - gap, cy + 1, COLOR);
                graphics.fill(cx + gap, cy, cx + gap + ARM, cy + 1, COLOR);
                graphics.fill(cx, cy - gap - ARM, cx + 1, cy - gap, COLOR);
            }
            case LINE -> {
                graphics.fill(cx - gap - ARM, cy, cx - gap, cy + 1, COLOR);
                graphics.fill(cx + gap, cy, cx + gap + ARM, cy + 1, COLOR);
            }
            case CIRCLE -> {
                int radius = 6 + Math.round(ClientHitFeedback.getSpread(aiming));
                for (int i = -radius; i <= radius; i++) {
                    int yOff = (int) Math.round(Math.sqrt(Math.max(0, radius * radius - i * i)));
                    graphics.fill(cx + i, cy - yOff, cx + i + 1, cy - yOff + 1, COLOR);
                    graphics.fill(cx + i, cy + yOff, cx + i + 1, cy + yOff + 1, COLOR);
                }
                graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, COLOR);
            }
            default -> {
                graphics.fill(cx - gap - ARM, cy, cx - gap, cy + 1, COLOR);
                graphics.fill(cx + gap, cy, cx + gap + ARM, cy + 1, COLOR);
                graphics.fill(cx, cy - gap - ARM, cx + 1, cy - gap, COLOR);
                graphics.fill(cx, cy + gap, cx + 1, cy + gap + ARM, COLOR);
            }
        }
    }

    /**
     * 命中/击杀标记：四个象限各一段朝外的斜线（近似上游 hit_marker 贴图的四枚楔形）。
     * 普通命中白色、爆头/击杀红色，随时间淡出；击杀时整体向外弹开最多 4 像素。
     */
    private static void drawHitMarker(GuiGraphicsExtractor graphics) {
        long now = GunTime.nowMillis();
        long killRemain = now - ClientHitFeedback.getKillTimestamp();
        long hitRemain = now - ClientHitFeedback.getHitTimestamp();
        boolean killActive = ClientHitFeedback.getKillTimestamp() >= 0
                && killRemain >= 0 && killRemain <= ClientHitFeedback.KEEP_TIME_MS;
        boolean hitActive = ClientHitFeedback.getHitTimestamp() >= 0
                && hitRemain >= 0 && hitRemain <= ClientHitFeedback.KEEP_TIME_MS;
        if (!killActive && !hitActive) {
            return;
        }
        long remain = killActive ? killRemain : hitRemain;
        float progress = remain / (float) ClientHitFeedback.KEEP_TIME_MS; // 1 → 0
        float offset = 1.5F + (killActive ? (1.0F - progress) * 4.0F : 0.0F);
        long headRemain = now - ClientHitFeedback.getHeadshotTimestamp();
        boolean headshot = ClientHitFeedback.getHeadshotTimestamp() >= 0
                && headRemain >= 0 && headRemain <= ClientHitFeedback.KEEP_TIME_MS;
        int alpha = Math.round((1.0F - progress) * 255.0F);
        if (alpha <= 0) {
            return;
        }
        int rgb = headshot ? 0xFF3B30 : 0xFFFFFF;
        int color = (alpha << 24) | rgb;

        float cx = graphics.guiWidth() / 2.0F;
        float cy = graphics.guiHeight() / 2.0F;
        org.joml.Matrix3x2fStack pose = graphics.pose();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                pose.pushMatrix();
                pose.translate(cx, cy);
                pose.rotate((float) Math.atan2(sy, sx));
                int inner = Math.round(offset + 1.0F);
                int mid = Math.round(offset + 4.0F);
                int outer = Math.round(offset + 8.0F);
                // 楔形：内端 1px 细，外端 3px 粗。
                graphics.fill(inner, 0, mid, 1, color);
                graphics.fill(mid, -1, outer, 2, color);
                pose.popMatrix();
            }
        }
    }

    public static void register() {
        // 直接替换原版准星 HUD 元素：持枪时由本元素接管，其余情况委托回原版。
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CROSSHAIR,
                GunCrosshairOverlay::new);
    }
}