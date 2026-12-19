package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.gameplay.ClientAmmoCount;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.pojo.TextShowData;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * display json 的 {@code text_show}：在模型指定骨骼上画文字（例如枪身/瞄具上的弹药计数）。
 *
 * <p>对齐上游 {@code TextShowRender + PapiManager}：
 * 文本先查语言键，再替换 {@code %ammo_count%} / {@code %player_name%} / {@code %rangefinder%} 占位符；
 * 位置取骨骼全局变换，随后绕 Z 转 180°、缩放 2/300×scale，与 BlockBench 里摆的枢轴一致。</p>
 */
public final class GunTextShowRenderer {
    private GunTextShowRenderer() {
    }

    /** 第一人称枪身：poseStack 必须已处于「枪模坐标系」。 */
    public static void submitGun(PoseStack poseStack, SubmitNodeCollector collector, BedrockModel model,
                                 @Nullable GunDisplayInstance display, ItemStack gunStack) {
        if (display == null) {
            return;
        }
        submit(poseStack, collector, model, null, display.getTextShows(), gunStack);
    }

    /** 配件（瞄具等）：mount 是挂点到枪模坐标系的变换矩阵。 */
    public static void submitAttachment(PoseStack poseStack, SubmitNodeCollector collector, BedrockModel model,
                                        @Nullable Matrix4f mount, @Nullable GunDisplayInstance display,
                                        ItemStack gunStack) {
        if (display == null) {
            return;
        }
        submit(poseStack, collector, model, mount, display.getTextShows(), gunStack);
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, BedrockModel model,
                               @Nullable Matrix4f mount, Map<String, TextShowData> textShows, ItemStack gunStack) {
        if (model == null || textShows == null || textShows.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        for (Map.Entry<String, TextShowData> entry : textShows.entrySet()) {
            BedrockBone bone = model.getBoneMap().get(entry.getKey());
            if (bone == null) {
                continue;
            }
            TextShowData cfg = entry.getValue();
            String text = resolveText(cfg, gunStack);
            if (text == null || text.isEmpty()) {
                continue;
            }
            int width = font.width(text);
            int xOffset = switch (cfg.getAlign()) {
                case "right" -> width;
                case "left" -> 0;
                default -> width / 2;
            };
            Matrix4f transform = bone.getGlobalTransform();
            if (mount != null) {
                transform = new Matrix4f(mount).mul(transform);
            }
            int lightValue = cfg.getLight();
            // 26.4 删掉了 LightTexture：直接打包「天光+块光」。
            int packedLight = (lightValue << 4) | (lightValue << 20);
            int color = 0xFF000000 | cfg.getColorInt();
            // 用 order(1)：文字要画在枪身/瞄具几何之后，否则会被自己的模型盖住。
            collector.order(1).submitText(poseStack, -xOffset, -font.lineHeight / 2.0F,
                    Component.literal(text).getVisualOrderText(), cfg.isShadow(),
                    Font.DisplayMode.NORMAL, packedLight, color, 0, 0);
            poseStack.popPose();
        }
    }

    private static String resolveText(TextShowData cfg, ItemStack stack) {
        String key = cfg.getText();
        if (key == null || key.isEmpty()) {
            return "";
        }
        String text = Language.getInstance().getOrDefault(key);
        if (text == null) {
            text = key;
        }
        if (text.contains("%ammo_count%")) {
            text = text.replace("%ammo_count%", String.valueOf(ammoCount(stack)));
        }
        if (text.contains("%player_name%")) {
            LocalPlayer player = Minecraft.getInstance().player;
            text = text.replace("%player_name%", player == null ? "" : player.getName().getString());
        }
        if (text.contains("%rangefinder%")) {
            text = text.replace("%rangefinder%", rangefinderText(cfg));
        }
        return text;
    }

    private static int ammoCount(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return 0;
        }
        GunData gunData = TimelessAPI.getClientGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData()).orElse(null);
        if (gunData == null) {
            return 0;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        int count = gun.useInventoryAmmo(stack) && player != null && player.getMainHandItem() == stack
                ? ClientAmmoCount.getCached(player, stack, gun)
                : gun.getCurrentAmmoCount(stack);
        if (gun.hasBulletInBarrel(stack) && gunData.getBolt() != Bolt.OPEN_BOLT) {
            count += 1;
        }
        return Math.max(0, count);
    }

    private static final String RANGEFINDER_MISS = "---";

    private static String rangefinderText(TextShowData cfg) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return RANGEFINDER_MISS;
        }
        int maxDistance = cfg.getRangefinderMaxDistance();
        if (maxDistance <= 0) {
            return RANGEFINDER_MISS;
        }
        HitResult hit = player.pick(maxDistance, 1.0F, true);
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            return RANGEFINDER_MISS;
        }
        Vec3 eye = player.getEyePosition();
        double distance = hit.getLocation().distanceTo(eye);
        int rounded = Mth.floor(distance + 0.5);
        int digits = Integer.toString(Mth.floor((float) maxDistance + 0.5)).length();
        String text = Integer.toString(rounded);
        return "0".repeat(Math.max(0, digits - text.length())) + text;
    }
}
