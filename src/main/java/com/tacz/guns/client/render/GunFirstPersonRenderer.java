package com.tacz.guns.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.model.AnimatedBedrockModel;
import com.tacz.guns.client.model.AnimatedModelCache;
import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.item.ItemStack;

/**
 * 第一人称持枪渲染。
 *
 * <p>26.4 把第一人称整个收进了 {@code FirstPersonHandsAndItemsRenderer.submitHandsWithItems}，
 * 内部全是 private 方法，唯一能插手的地方是方法头。所以这里做成一个「要不要接管」的判断：
 * 返回 true 时 Mixin 会取消原版的手臂/物品绘制，只留我们自己画的枪。</p>
 *
 * <p>第一版只做「腰射 / 瞄具」两段式插值：瞄准进度 0 时枪在右下，1 时移到屏幕中心并缩小，
 * 中间线性过渡。开火后坐的位移由 {@link #recoil} 在这段过渡上叠加，衰减由 tick 驱动。</p>
 */
public final class GunFirstPersonRenderer {
    private GunFirstPersonRenderer() {
    }

    /** 腰射位姿。 */
    private static final float HIP_X = 0.62F;
    private static final float HIP_Y = -0.52F;
    private static final float HIP_Z = -0.72F;
    private static final float HIP_SCALE = 0.40F;
    /** 瞄准位姿（枪移到屏幕中偏右，缩小以免糊住准星）。 */
    private static final float AIM_X = 0.0F;
    private static final float AIM_Y = -0.30F;
    private static final float AIM_Z = -0.55F;
    private static final float AIM_SCALE = 0.30F;

    /** 当前后坐位移（格），由 {@code LocalPlayerShoot} 累加、每 tick 衰减。 */
    private static float recoil;

    /** 开火时调用，给一个向后的位移量。 */
    public static void kick(float amount) {
        recoil = Math.min(recoil + amount, 0.35F);
    }

    /** 每 tick 衰减。 */
    public static void tick() {
        recoil *= 0.72F;
        if (recoil < 0.002F) {
            recoil = 0F;
        }
    }

    public static void reset() {
        recoil = 0F;
    }

    /**
     * 尝试接管第一人称绘制。
     *
     * @return true 表示已经画了枪，调用方应取消原版的手臂与物品绘制
     */
    public static boolean submit(PoseStack poseStack, SubmitNodeCollector collector, int light) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (IGun.getIGunOrNull(stack) == null) {
            return false;
        }
        GunDisplayInstance display = TimelessAPI.getGunDisplay(stack).orElse(null);
        if (display == null) {
            return false;
        }
        AnimatedBedrockModel animated = AnimatedModelCache.get(display.getModel());
        if (animated == null) {
            return false;
        }

        float aim = IGunOperator.fromLivingEntity(player).getSynAimingProgress();
        float x = lerp(HIP_X, AIM_X, aim);
        float y = lerp(HIP_Y, AIM_Y, aim);
        float z = lerp(HIP_Z, AIM_Z, aim) + recoil;
        float scale = lerp(HIP_SCALE, AIM_SCALE, aim);

        poseStack.pushPose();
        poseStack.translate(x, y + recoil * 0.35F, z);
        // 瞄准时枪身稍微向左转，让准星对准屏幕中心。
        poseStack.mulPose(new org.joml.Matrix4f().rotation(com.mojang.math.Axis.YP.rotationDegrees(-12.0F * aim)));
        poseStack.mulPose(new org.joml.Matrix4f().rotation(com.mojang.math.Axis.XP.rotationDegrees(4.0F * aim)));
        poseStack.scale(scale, scale, scale);

        RenderType renderType = RenderTypes.entityCutout(
                BedrockModelIds.toTextureFile(display.getTexture()));
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> animated.getModel().renderToBuffer(pose, consumer, light, 0));
        poseStack.popPose();
        return true;
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
