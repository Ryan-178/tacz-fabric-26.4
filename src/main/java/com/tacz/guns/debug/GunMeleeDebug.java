package com.tacz.guns.debug;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** 移植占位：近战调试可视化，26.4 渲染管线变更后需要单独实现。 */
public final class GunMeleeDebug {
    public static boolean debug = false;

    private GunMeleeDebug() {
    }

    public static void showRange(LivingEntity user, int distance, Vec3 centrePos, Vec3 eyeVec, float rangeAngle) {
        // 客户端可视化留待 M5，启用前只记日志。
    }
}
