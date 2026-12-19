package com.tacz.guns.client.animation.third;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 第三人称持枪姿态注册表。
 *
 * <p>枪包的 display JSON 里用 {@code third_person_animation} 指定姿态名（默认 {@code default}），
 * 模组/整合包可以通过 {@code TimelessAPI.registerThirdPersonAnimation(name, animation)} 追加自定义姿态。</p>
 */
public final class ThirdPersonManager {
    private static final Map<String, IThirdPersonAnimation> CACHE = new ConcurrentHashMap<>();
    private static final String RESERVED_DEFAULT_NAME = "default";

    /** 通用步枪/手枪持握：右手夹枪、左手托护木，瞄准时双臂抬到肩线。 */
    private static final IThirdPersonAnimation DEFAULT = new IThirdPersonAnimation() {
        @Override
        public void animateGunHold(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head) {
            rightArm.yRot = -0.3F + head.yRot;
            leftArm.yRot = 0.8F + head.yRot;
            rightArm.xRot = -1.4F + head.xRot;
            leftArm.xRot = -1.4F + head.xRot;
        }

        @Override
        public void animateGunAim(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head, float aimProgress) {
            float lerp1 = Mth.lerp(aimProgress, 0.3F, 0.35F);
            float lerp2 = Mth.lerp(aimProgress, 1.4F, 1.6F);
            rightArm.yRot = -lerp1 + head.yRot;
            leftArm.yRot = 0.8F + head.yRot;
            rightArm.xRot = -lerp2 + head.xRot;
            leftArm.xRot = -lerp2 + head.xRot;
        }
    };

    /** 加特林/重机枪：上身随枪口转向，双臂一前一后环抱。 */
    private static final IThirdPersonAnimation MINI_GUN = new IThirdPersonAnimation() {
        @Override
        public void animateGunHold(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head) {
            body.yRot = head.yRot + 0.8F;
            double cosTheta = Math.cos(-body.yRot);
            double sinTheta = Math.sin(-body.yRot);

            float x = rightArm.x;
            rightArm.x = (float) (x * cosTheta);
            rightArm.z = (float) (x * sinTheta);
            rightArm.yRot = -1.0F + body.yRot;
            rightArm.xRot = -0.1F + body.xRot;

            float x2 = leftArm.x;
            leftArm.x = (float) (x2 * cosTheta);
            leftArm.z = (float) (x2 * sinTheta);
            leftArm.yRot = -0.1F + body.yRot;
            leftArm.xRot = -1.0F + body.xRot;
        }

        @Override
        public void animateGunAim(LivingEntity entity, ModelPart rightArm, ModelPart leftArm, ModelPart body, ModelPart head, float aimProgress) {
            animateGunHold(entity, rightArm, leftArm, body, head);
        }
    };

    private ThirdPersonManager() {
    }

    /** 注册内置姿态，客户端初始化时调用一次。 */
    public static void registerDefault() {
        CACHE.put(RESERVED_DEFAULT_NAME, DEFAULT);
        CACHE.put("minigun", MINI_GUN);
    }

    public static void register(String name, IThirdPersonAnimation animation) {
        if (name == null || name.isEmpty() || RESERVED_DEFAULT_NAME.equals(name) || animation == null) {
            return;
        }
        CACHE.put(name, animation);
    }

    public static IThirdPersonAnimation getAnimation(String name) {
        if (name == null) {
            return DEFAULT;
        }
        return CACHE.getOrDefault(name, DEFAULT);
    }

    public static boolean isRegistered(String name) {
        return name != null && CACHE.containsKey(name);
    }
}