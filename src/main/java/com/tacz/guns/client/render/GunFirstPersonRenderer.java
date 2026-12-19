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
import net.minecraft.resources.Identifier;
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

    /** 第一人称缩放：模型 16 像素 = 1 格，枪模型普遍 33 像素长，0.45 倍才接近真枪比例。 */
    private static final float FIRST_PERSON_SCALE = 0.38F;

    /** 装了 scope=true 的瞄具时，瞄准进度超过此值就隐藏第一人称枪模（交给 ScopeOverlay 接管）。 */
    private static final float SCOPE_HIDE_PROGRESS = 0.8F;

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
        AnimatedBedrockModel animated = AnimatedModelCache.get(display.getModel(), display.getAnimation(), display.getDefaultAnimationType());
        if (animated == null) {
            return false;
        }

        float aim = IGunOperator.fromLivingEntity(player).getSynAimingProgress();
        // 装了真瞄具且已举镜完成：圆形罩层（ScopeOverlay）已把画面接管成镜内视野，
        // 此时不能再用第一人称枪模去挡镜片正中，直接跳过绘制（同时禁掉原版手臂）。
        if (aim >= SCOPE_HIDE_PROGRESS) {
            IGun gunItem = (IGun) stack.getItem();
            GunDisplayInstance scope = com.tacz.guns.client.gui.overlay.ScopeOverlay.scopeDisplay(stack, gunItem);
            if (scope != null && scope.isScope()) {
                return true;
            }
        }
        // 机位不再手调：枪包里每把枪都有一个「摄像机骨骼」——腰射是 idle_view、开镜是 iron_view，
        // 把它在模型空间里的变换求逆乘到 PoseStack 上，枪就正好落在作者摆好的位置。
        // 这比手写 translate/rotate/scale 靠谱得多：每把枪的长度、握持点都不一样，
        // 手调的结果只能对一把枪好看，换成手枪/狙击枪就跑偏。
        org.joml.Matrix4f idle = animated.getModel().getPositioningNodeInverse("idle_view", new org.joml.Matrix4f());
        org.joml.Matrix4f iron = animated.getModel().getPositioningNodeInverse("iron_view", new org.joml.Matrix4f());
        org.joml.Matrix4f view = lerpMatrix(idle, iron, aim);

        poseStack.pushPose();
        // 先做「画面里的位置微调」，再缩放、再套机位逆矩阵：
        // 逆矩阵已经把摄像机放到 idle_view/iron_view 的原点上，剩下的就是让枪别糊在脸上。
        // 开镜时偏移量按 (1 - aim) 收敛到 0，准心才会和瞄具对齐。
        float offset = 1.0F - aim;
        poseStack.translate(0.16F * offset, -0.10F * offset, -0.28F * offset + recoil);
        float scale = FIRST_PERSON_SCALE * (1.0F - 0.15F * aim);
        // display 的 model_fov / zoom_model_fov：把模型单独投影 FOV 换算成透视缩放，
        // 70(FOV) 的默认值下系数恰好为 1，保持原比例。
        float worldFov = Minecraft.getInstance().options.fov().get().floatValue();
        float modelFov = lerp(display.getModelFov(), display.getZoomModelFov(), aim);
        if (worldFov > 1.0F && modelFov > 1.0F) {
            float fovScale = (float) (Math.tan(Math.toRadians(worldFov) / 2.0D)
                    / Math.tan(Math.toRadians(modelFov) / 2.0D));
            scale *= Math.max(0.2F, Math.min(3.0F, fovScale));
        }
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(view);

        RenderType renderType = RenderTypes.entityCutout(
                BedrockModelIds.toTextureFile(display.getTexture()));
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> animated.getModel().renderToBuffer(pose, consumer, light,
                        net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY));
        // 瞄具、枪口、枪托、握把跟着枪一起画；不画的话装了配件等于没装。
        GunAttachmentRenderer.submit(poseStack, collector, stack, animated.getModel(), light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        // 枪口火光：与枪身同一个 PoseStack，逐帧跟着 muzzle_flash 骨骼（后坐/开镜都会跟随）。
        GunMuzzleFlash.submitFirstPerson(poseStack, collector, display, animated.getModel(), light);
        // 抛出的弹壳：在枪模坐标系里做抛体+自转，弹壳模型/贴图来自弹药 display。
        com.tacz.guns.resource.pojo.data.gun.GunData gunData = TimelessAPI
                .getClientGunIndex(com.tacz.guns.api.item.IGun.getIGunOrNull(stack).getGunId(stack))
                .map(com.tacz.guns.client.resource.index.ClientGunIndex::getGunData).orElse(null);
        GunShellRenderer.submit(poseStack, collector, display, gunData, animated.getModel(), light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        // display 的 text_show：贴在指定骨骼上的文字（弹药计数等）。
        GunTextShowRenderer.submitGun(poseStack, collector, animated.getModel(), display, stack);
        poseStack.popPose();
        return true;
    }

    /** 逐元素线性插值两个 4x4 矩阵：腰射→开镜之间做平滑过渡（同上游 applyMatrixLerp）。 */
    private static org.joml.Matrix4f lerpMatrix(org.joml.Matrix4f from, org.joml.Matrix4f to, float t) {
        if (t <= 0.0F) {
            return new org.joml.Matrix4f(from);
        }
        if (t >= 1.0F) {
            return new org.joml.Matrix4f(to);
        }
        org.joml.Matrix4f out = new org.joml.Matrix4f();
        float[] a = new float[16];
        float[] b = new float[16];
        from.get(a);
        to.get(b);
        for (int i = 0; i < 16; i++) {
            a[i] = a[i] + (b[i] - a[i]) * t;
        }
        return out.set(a);
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
