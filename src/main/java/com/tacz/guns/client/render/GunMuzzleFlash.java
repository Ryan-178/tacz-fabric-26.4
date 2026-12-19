package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.modifier.custom.SilenceModifier;
import com.tacz.guns.util.time.GunTime;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 枪口火光（贴图四边形），对应上游 1.20.1 的 {@code MuzzleFlashRender}。
 *
 * <p>1.20.1 的做法是：开火时记一个时间戳，之后 50ms 内每一帧都在 bedrock 模型的
 * {@code muzzle_flash} 骨骼位置画两个叠在一起的方块面——底层用 {@code entityTranslucent}
 * 画半透明火光，上层用 {@code energySwirl}（叠加混合）画一个半径减半的高亮核心，
 * 两层都绕枪管轴随机转一个角度，前 25ms 由小放大到 {@code 0.5 × muzzle_flash.scale}。
 * 火光逐帧从骨骼算变换，所以后坐、摆动、开镜都自动跟随枪口。</p>
 *
 * <p>枪包里的 {@code muzzle_flash.type} 写了 {@code renew}（雪暴粒子系统）——那套粒子引擎
 * 没有移植过来，但 {@code texture} 和 {@code scale} 两个字段在 renew 枪上照样有值，
 * 所以这里统一按 {@code default} 的贴图四边形来画，效果与 1.20.1 关掉 renew 时一致。</p>
 */
public final class GunMuzzleFlash {
    private GunMuzzleFlash() {
    }

    /** 上游 {@code TIME_RANGE}：火光总显示时长（毫秒）。 */
    private static final long TIME_RANGE = 50L;
    /** 前半段时间用来「从小长大」，之后保持满尺寸。 */
    private static final float SCALE_TIME = TIME_RANGE / 2.0F;

    /** 枪口挂点骨骼名（模型里自带，渲染时不可见，只提供位置）。 */
    private static final String MUZZLE_BONE = "muzzle_flash";

    /** 本机第一人称的开火时间戳；-1 表示还没开过火。 */
    private static volatile long localShootTimestamp = -1L;
    /** 本次火光绕枪管轴的随机转角（度），每次开火换一次。 */
    private static volatile float randomRotate = 0.0F;
    /** 第三人称：按射手记录开火时间戳。WeakHashMap 避免实体卸载后泄漏。 */
    private static final Map<LivingEntity, Long> ENTITY_SHOOT_TIMESTAMPS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** 本机开火（{@code LocalPlayerShoot} 预测命中时调用）。 */
    public static void onShoot() {
        localShootTimestamp = GunTime.nowMillis();
        randomRotate = (float) (Math.random() * 360.0D);
    }

    /** 任意射手开火（本机预测 + 服务端广播的其他玩家）。 */
    public static void onEntityShoot(@Nullable LivingEntity shooter) {
        if (shooter != null) {
            ENTITY_SHOOT_TIMESTAMPS.put(shooter, GunTime.nowMillis());
        }
    }

    /** 离开世界 / 换时间基准时清空，避免旧时间戳在下一局里闪一下。 */
    public static void resetTimestamps() {
        localShootTimestamp = -1L;
        ENTITY_SHOOT_TIMESTAMPS.clear();
    }

    /**
     * 第一人称（本机玩家）的枪口火光。
     *
     * @param poseStack 当前必须已经处于「枪模坐标系」（与画枪身同一个 PoseStack）
     */
    public static void submitFirstPerson(PoseStack poseStack, SubmitNodeCollector collector,
                                         @Nullable GunDisplayInstance display, @Nullable BedrockModel model, int light) {
        if (display == null || model == null) {
            return;
        }
        long timestamp = localShootTimestamp;
        if (timestamp < 0L) {
            return;
        }
        submitIfActive(poseStack, collector, display, model, light, timestamp,
                net.minecraft.client.Minecraft.getInstance().player);
    }

    /**
     * 第三人称（任意持枪实体）的枪口火光：按实体计时，逐帧跟随枪口骨骼。
     *
     * @param poseStack 当前必须已经处于「枪模坐标系」（与画枪身同一个 PoseStack）
     */
    public static void submitThirdPerson(PoseStack poseStack, SubmitNodeCollector collector,
                                         @Nullable GunDisplayInstance display, @Nullable BedrockModel model,
                                         int light, @Nullable LivingEntity shooter) {
        if (shooter == null || display == null || model == null) {
            return;
        }
        Long timestamp = ENTITY_SHOOT_TIMESTAMPS.get(shooter);
        if (timestamp == null) {
            return;
        }
        if (!submitIfActive(poseStack, collector, display, model, light, timestamp, shooter)) {
            ENTITY_SHOOT_TIMESTAMPS.remove(shooter);
        }
    }

    private static boolean submitIfActive(PoseStack poseStack, SubmitNodeCollector collector,
                                          GunDisplayInstance display, BedrockModel model, int light,
                                          long timestamp, @Nullable LivingEntity shooter) {
        long elapsed = GunTime.nowMillis() - timestamp;
        if (elapsed < 0L || elapsed > TIME_RANGE) {
            return false;
        }
        Identifier rawTexture = display.getMuzzleFlashTexture();
        if (rawTexture == null) {
            return false;
        }
        // display 里写的是资源短 id（tacz:flash/common_muzzle_flash），
        // RenderTypes 要的是完整贴图路径（tacz:textures/flash/common_muzzle_flash.png）。
        Identifier texture = BedrockModelIds.toTextureFile(rawTexture);
        if (texture == null) {
            return false;
        }
        BedrockBone muzzle = model.getBone(MUZZLE_BONE);
        if (muzzle == null) {
            return false;
        }
        if (isSilenced(shooter)) {
            // 装了消音器就不画火光（上游同款判断，走配件缓存的 silence 属性）。
            return true;
        }

        float full = 0.5F * display.getMuzzleFlashScale();
        float scale = elapsed < SCALE_TIME ? full * (elapsed / SCALE_TIME) : full;
        if (scale <= 0.0F) {
            return true;
        }

        Matrix4f boneTransform = muzzle.getGlobalTransform();

        // 底层：半透明火光。z 偏移取上游 SlotModel 的值：贴图平面中心在枪口骨骼原点、
        // 往枪口前方(-Z)挪 1/32 格（缩放后），避免与枪管端面 z-fighting。
        submitLayer(poseStack, collector, RenderTypes.entityTranslucent(texture),
                boneTransform, scale, light, -0.03125F);
        // 上层：叠加混合的高亮核心，半径减半（上游 RenderType.energySwirl(texture, 1, 1)）。
        // 往摄像机方向(+Z)再抬 0.004，保证两层共面时不会被深度测试挡掉。
        submitLayer(poseStack, collector, RenderTypes.energySwirl(texture, 1.0F, 1.0F),
                boneTransform, scale * 0.5F, light, -0.03125F + 0.004F);
        return true;
    }

    private static void submitLayer(PoseStack poseStack, SubmitNodeCollector collector, RenderType renderType,
                                    Matrix4f boneTransform, float scale, int light, float zOffset) {
        poseStack.pushPose();
        poseStack.last().pose().mul(boneTransform);
        poseStack.last().normal().mul(new Matrix3f(boneTransform));
        // 绕枪管轴（局部 Z）随机旋转，再缩放；两层共用同一次开火抽到的角度。
        poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(randomRotate)));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, 0.0F, zOffset);
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> submitQuad(pose, consumer, light));
        poseStack.popPose();
    }

    /** 1×1 的平面，正面朝 +Z（枪口指向 -Z，摄像机在 +Z 一侧看到正面）。 */
    private static void submitQuad(PoseStack pose, VertexConsumer consumer, int light) {
        // 26.4 的几何管线按四边形一组读顶点，顺序保持 (左下, 右下, 右上, 左上)。
        quadVertex(pose, consumer, -0.5F, -0.5F, 0.0F, 0.0F, 1.0F, light);
        quadVertex(pose, consumer, 0.5F, -0.5F, 0.0F, 1.0F, 1.0F, light);
        quadVertex(pose, consumer, 0.5F, 0.5F, 0.0F, 1.0F, 0.0F, light);
        quadVertex(pose, consumer, -0.5F, 0.5F, 0.0F, 0.0F, 0.0F, light);
    }

    private static void quadVertex(PoseStack pose, VertexConsumer consumer, float x, float y, float z,
                                   float u, float v, int light) {
        consumer.addVertex(pose.last(), x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    /** 装了消音器（silence 属性为 true）就不画火光。任何异常都按「没消音」处理，绝不因配件缓存拖垮渲染。 */
    private static boolean isSilenced(@Nullable LivingEntity shooter) {
        if (shooter == null) {
            return false;
        }
        try {
            AttachmentCacheProperty property = IGunOperator.fromLivingEntity(shooter).getCacheProperty();
            if (property != null) {
                Pair<Integer, Boolean> silence = property.getCache(SilenceModifier.ID);
                return silence != null && Boolean.TRUE.equals(silence.right());
            }
        } catch (RuntimeException ignored) {
            // 缓存尚未求值等情况：保持默认（无消音）。
        }
        return false;
    }
}