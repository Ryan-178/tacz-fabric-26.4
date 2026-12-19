package com.tacz.guns.client.gui.overlay;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.ScopeLensConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 开镜后的瞄具视野遮罩：模拟镜筒黑边、镜片色调与热成像滤镜，并叠加简单分划。
 * 对应上游 {@code ScopeOverlay}；着色器失真在无画质预设时用逐行圆形遮罩近似。
 */
public final class ScopeOverlay implements HudElement {
    @Override
    public void update(net.minecraft.client.DeltaTracker deltaTracker) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gui.hud.isHidden() || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return;
        }
        float aiming = IGunOperator.fromLivingEntity(player).getSynAimingProgress();
        if (aiming <= 0.1F) {
            return;
        }
        GunDisplayInstance display = scopeDisplay(stack, gun);
        if (display == null || !display.isScope()) {
            return;
        }
        ScopeLensConfig lens = display.getScopeLens();
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        float cx = w / 2.0F;
        float cy = h / 2.0F;
        float radius = Math.min(w, h) * 0.44F;
        float alpha = Math.min(1.0F, aiming * 1.2F);

        // 镜片色调 / 热成像整体色调（只作用于圆内，先画色调再遮黑边）。
        int overlayColor = lens.isThermal() ? 0xFF8A8A8A : lens.getTint();
        int overlayAlpha = Math.round(alpha * Math.min(1.0F, Math.max(0.0F, lens.getTintStrength())) * 255.0F);
        if (overlayAlpha > 0) {
            int tint = (overlayAlpha << 24) | (overlayColor & 0xFFFFFF);
            for (int y = (int) (cy - radius); y <= (int) (cy + radius); y++) {
                double dy = (y + 0.5F) - cy;
                double half = Math.sqrt(Math.max(0.0D, radius * radius - dy * dy));
                int x0 = (int) Math.round(cx - half);
                int x1 = (int) Math.round(cx + half);
                if (x1 > x0) {
                    graphics.fill(x0, y, x1, y + 1, tint);
                }
            }
        }
        // 镜筒黑边：圆外整片涂黑。
        int black = (Math.round(alpha * 255.0F) << 24);
        for (int y = 0; y < h; y++) {
            double dy = (y + 0.5F) - cy;
            int x0;
            int x1;
            if (Math.abs(dy) >= radius) {
                x0 = 0;
                x1 = 0;
                graphics.fill(0, y, w, y + 1, black);
                continue;
            }
            double half = Math.sqrt(Math.max(0.0D, radius * radius - dy * dy));
            x0 = (int) Math.round(cx - half);
            x1 = (int) Math.round(cx + half);
            if (x0 > 0) {
                graphics.fill(0, y, x0, y + 1, black);
            }
            if (x1 < w) {
                graphics.fill(x1, y, w, y + 1, black);
            }
        }
        // 镜片暗角：在圆周附近叠一圈半透明黑。
        if (lens.getVignetteStrength() > 0.01F) {
            int vAlpha = Math.round(alpha * Math.min(1.0F, lens.getVignetteStrength()) * 150.0F);
            int vignette = (vAlpha << 24);
            float inner = radius * (1.0F - Math.min(0.9F, lens.getVignetteWidth()));
            for (int y = (int) (cy - radius); y <= (int) (cy + radius); y++) {
                double dy = (y + 0.5F) - cy;
                double halfOuter = Math.sqrt(Math.max(0.0D, radius * radius - dy * dy));
                double halfInner = Math.abs(dy) < inner ? Math.sqrt(Math.max(0.0D, inner * inner - dy * dy)) : 0.0D;
                int xo0 = (int) Math.round(cx - halfOuter);
                int xo1 = (int) Math.round(cx + halfOuter);
                int xi0 = (int) Math.round(cx - halfInner);
                int xi1 = (int) Math.round(cx + halfInner);
                if (xo1 > xo0 && vignette != 0) {
                    if (xi0 > xo0) {
                        graphics.fill(xo0, y, Math.min(xi0, xo1), y + 1, vignette);
                    }
                    if (xi1 < xo1) {
                        graphics.fill(Math.max(xi1, xo0), y, xo1, y + 1, vignette);
                    }
                }
            }
        }
        // 分划：细十字 + 中心点，热成像用白色分划。
        int reticle = Math.round(alpha * 255.0F) << 24 | (lens.isThermal() ? 0xFFFFFF : 0x101010);
        int gap = Math.round(radius * 0.18F);
        graphics.fill((int) cx - 1, (int) cy - 1, (int) cx + 1, (int) cy + 1, reticle);
        graphics.fill((int) cx - gap, (int) cy, (int) cx - gap + 6, (int) cy + 1, reticle);
        graphics.fill((int) cx + gap - 5, (int) cy, (int) cx + gap, (int) cy + 1, reticle);
        graphics.fill((int) cx, (int) cy - gap, (int) cx + 1, (int) cy - gap + 6, reticle);
        graphics.fill((int) cx, (int) cy + gap - 5, (int) cx + 1, (int) cy + gap, reticle);
    }

    /**
     * 返回当前瞄准时应该使用的 display：装了「真瞄具」(display 里 scope=true) 就用瞄具自己的 display，
     * 否则退回枪械 display（机械瞄具，不画圆形遮罩）。第一人称渲染也用它判断要不要隐藏枪模。
     */
    public static GunDisplayInstance scopeDisplay(ItemStack stack, IGun gun) {
        ItemStack attachment = gun.getAttachment(stack, com.tacz.guns.api.item.attachment.AttachmentType.SCOPE);
        if (!attachment.isEmpty()) {
            com.tacz.guns.api.item.IAttachment iAttachment =
                    com.tacz.guns.api.item.IAttachment.getIAttachmentOrNull(attachment);
            if (iAttachment != null) {
                GunDisplayInstance attachmentDisplay = TimelessAPI.getClientAttachmentIndex(
                                iAttachment.getAttachmentId(attachment))
                        .map(com.tacz.guns.client.resource.index.ClientAttachmentIndex::getDisplay)
                        .orElse(null);
                if (attachmentDisplay != null && attachmentDisplay.isScope()) {
                    return attachmentDisplay;
                }
            }
        }
        return TimelessAPI.getGunDisplay(stack).orElse(null);
    }

    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "scope_overlay"), new ScopeOverlay());
    }
}
