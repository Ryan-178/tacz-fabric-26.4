package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockBone;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientAmmoIndex;
import com.tacz.guns.client.resource.pojo.ShellEjection;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.util.time.GunTime;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 抛壳（抛出的弹壳）渲染，对应上游 1.20.1 的 {@code ShellRender}。
 *
 * <p>开火时 {@link #eject} 往队列里放一条记录（时间戳 + 随机速度偏移）；此后每一帧在枪模的
 * 坐标系里按 {@code display.shell} 的物理参数画一个 3D 弹壳模型：</p>
 * <ul>
 *   <li>起点是枪模的 {@code shell} 骨骼（没有就找 {@code shell_1}、{@code shell_2}…），
 *       在「第一次被渲染的那一帧」把「枪根位姿 × 骨骼全局变换」缓存下来——之后弹壳就留在
 *       那一个位姿空间里飞，不跟着枪管/视角走；</li>
 *   <li>位移是匀变速直线运动：{@code p(t) = (v0 + random) * t + 0.5 * a * t²}，
 *       其中 +X 向右（抛壳窗一侧）、+Y 向上、+Z 向后（枪口朝 -Z）；</li>
 *   <li>姿态按 {@code angular_velocity * t} 绕三轴翻滚；</li>
 *   <li>模型 / 贴图优先取枪 display 自带的，否则取弹药 display 的 {@code shell.model/texture}；</li>
 *   <li>超过 {@code living_time} 秒（或换了 {@code GunTime} 纪元）就丢弃。</li>
 * </ul>
 */
public final class GunShellRenderer {
    private static final int MAX_SHELLS = 128;

    private static final class Shell {
        final long timestamp;
        final long epoch;
        final float randomX;
        final float randomY;
        final float randomZ;
        @Nullable
        Matrix4f pose;
        @Nullable
        Matrix3f normal;

        Shell(long timestamp, long epoch, float randomX, float randomY, float randomZ) {
            this.timestamp = timestamp;
            this.epoch = epoch;
            this.randomX = randomX;
            this.randomY = randomY;
            this.randomZ = randomZ;
        }
    }

    /** 渲染线程（submit）与主线程/工作线程（eject）都会碰这张队列，统一用同步块保护。 */
    private static final ArrayDeque<Shell> QUEUE = new ArrayDeque<>();

    private GunShellRenderer() {
    }

    /** 开火时调用：按 display 的 {@code shell} 参数排队一枚弹壳。没有抛壳配置的枪直接忽略。 */
    public static void eject(@Nullable GunDisplayInstance display) {
        if (display == null) {
            return;
        }
        ShellEjection ejection = display.getShellEjection();
        if (ejection == null) {
            return;
        }
        float[] randomVelocity = ejection.getRandomVelocity();
        Shell shell = new Shell(GunTime.nowMillis(), GunTime.epoch(),
                (float) (Math.random() * randomVelocity[0]),
                (float) (Math.random() * randomVelocity[1]),
                (float) (Math.random() * randomVelocity[2]));
        synchronized (QUEUE) {
            while (QUEUE.size() >= MAX_SHELLS) {
                QUEUE.pollFirst();
            }
            QUEUE.addLast(shell);
        }
    }

    /** 离开世界 / 清缓存时调用。 */
    public static void reset() {
        synchronized (QUEUE) {
            QUEUE.clear();
        }
    }

    /**
     * 每帧调用（与枪身同一个 {@code poseStack}，即枪模根坐标系）。
     *
     * @param poseStack 枪模根位姿（第一人称/第三人称均已把机位、缩放、后坐乘进去）
     * @param gunModel  枪模（用来找 {@code shell} 骨骼的全局变换）
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector,
                              @Nullable GunDisplayInstance display, @Nullable GunData gunData,
                              @Nullable BedrockModel gunModel, int light, int overlay) {
        if (display == null) {
            return;
        }
        ShellEjection ejection = display.getShellEjection();
        if (ejection == null) {
            reset();
            return;
        }
        long lifetime = (long) (ejection.getLivingTime() * 1000.0F);
        long now = GunTime.nowMillis();
        long epoch = GunTime.epoch();
        List<Shell> snapshot;
        synchronized (QUEUE) {
            while (!QUEUE.isEmpty()) {
                Shell first = QUEUE.peekFirst();
                if (first.epoch != epoch || now - first.timestamp > lifetime) {
                    QUEUE.pollFirst();
                } else {
                    break;
                }
            }
            if (QUEUE.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(QUEUE);
        }

        // 弹壳的模型 / 贴图：枪 display 自带 > 弹药 display 的 shell 字段。
        Identifier modelId = display.getShellModel();
        Identifier textureId = display.getShellTexture();
        if (modelId == null || textureId == null) {
            if (gunData != null && gunData.getAmmoId() != null) {
                ClientAmmoIndex ammoIndex = TimelessAPI.getClientAmmoIndex(gunData.getAmmoId()).orElse(null);
                if (ammoIndex != null) {
                    if (modelId == null) {
                        modelId = ammoIndex.getDisplay().getShellModel();
                    }
                    if (textureId == null) {
                        textureId = ammoIndex.getDisplay().getShellTexture();
                    }
                }
            }
        }
        if (modelId == null || textureId == null) {
            return;
        }
        BedrockModel shellModel = BedrockModelResourceSet.getInstance().getModel(modelId);
        if (shellModel == null) {
            return;
        }
        Identifier textureFile = BedrockModelIds.toTextureFile(textureId);
        if (textureFile == null) {
            return;
        }
        BedrockBone shellBone = gunModel == null ? null : findShellBone(gunModel);
        if (shellBone == null) {
            return;
        }
        Matrix4f boneTransform = shellBone.getGlobalTransform();
        // 「枪根位姿 × 骨骼全局变换」= 抛壳窗在当前相机/世界空间里的位姿。
        Matrix4f spawnPose = new Matrix4f(poseStack.last().pose()).mul(boneTransform);
        Matrix3f spawnNormal = new Matrix3f(poseStack.last().normal()).mul(new Matrix3f(boneTransform));

        float[] initialVelocity = ejection.getInitialVelocity();
        float[] acceleration = ejection.getAcceleration();
        float[] angularVelocity = ejection.getAngularVelocity();
        // 与枪身一致的单参 entityCutout（内部为 outline=true 的变体）。
        RenderType renderType = RenderTypes.entityCutout(textureFile);

        for (Shell shell : snapshot) {
            if (shell.pose == null || shell.normal == null) {
                // 第一次渲染：把当时的位姿钉在这一枚弹壳上，之后不随武器移动。
                shell.pose = new Matrix4f(spawnPose);
                shell.normal = new Matrix3f(spawnNormal);
            }
            double t = (now - shell.timestamp) / 1000.0D;
            if (t < 0.0D) {
                continue;
            }
            double x = (initialVelocity[0] + shell.randomX) * t + 0.5D * acceleration[0] * t * t;
            double y = (initialVelocity[1] + shell.randomY) * t + 0.5D * acceleration[1] * t * t;
            double z = (initialVelocity[2] + shell.randomZ) * t + 0.5D * acceleration[2] * t * t;

            PoseStack pose = new PoseStack();
            pose.last().pose().mul(shell.pose);
            pose.last().normal().mul(shell.normal);
            pose.translate((float) x, (float) y, (float) z);
            pose.rotate(new Quaternionf().rotationX((float) Math.toRadians(angularVelocity[0] * t)));
            pose.rotate(new Quaternionf().rotationY((float) Math.toRadians(angularVelocity[1] * t)));
            pose.rotate(new Quaternionf().rotationZ((float) Math.toRadians(angularVelocity[2] * t)));
            // 注意：上游 ShellRender 在自转后会额外 translate(0, -1.5, 0)，但那是 1.5 格（模型单位是格，
            // 不是像素）并且作用于旋转后的弹壳局部坐标系——照抄会把这颗 7cm 的小弹壳甩出屏幕外，
            // 实测（client149）确实完全看不到弹壳。弹壳模型本身已围绕原点建模（cube y ∈ [-0.84, 0.30] px），
            // 这里不再加任何偏移，抛壳窗骨骼原点就是弹壳出生点。
            BedrockRender.submit(collector, pose, renderType,
                    (shellPose, consumer) -> shellModel.renderToBuffer(shellPose, consumer, light, overlay));
        }
    }

    /** 上游约定：抛壳窗依次叫 {@code shell}、{@code shell_1}、{@code shell_2}…，取第一个存在的。 */
    @Nullable
    private static BedrockBone findShellBone(BedrockModel model) {
        BedrockBone bone = model.getBone("shell");
        if (bone != null) {
            return bone;
        }
        for (int i = 1; i <= 4; i++) {
            bone = model.getBone("shell_" + i);
            if (bone != null) {
                return bone;
            }
        }
        return null;
    }
}