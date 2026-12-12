import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockAnimationFile;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;
import com.google.gson.Gson;
import com.maydaymemory.mae.basic.BoneTransform;
import com.maydaymemory.mae.basic.Pose;
import com.maydaymemory.mae.control.runner.AnimationContext;
import com.maydaymemory.mae.control.runner.AnimationRunner;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 动画采样自检：不需要 OpenGL，也不需要跑客户端。
 *
 * <p>做法是拿一个真实的 bedrock 模型 + 一个真实的动画文件，把进度推到某个时刻，
 * 让 mae 求值出一个 {@link Pose}，再套到模型骨骼上，看骨骼变换是不是真的变了。
 * 这一步通了，说明「动画数据 → 骨骼姿态」这条链路可用；剩下只差每帧把时间喂进去。</p>
 */
public final class AnimationCheck {
    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args.length > 0 ? args[0] : "src/main/resources/assets/tacz");
        Gson gson = GsonUtil.CLIENT_GSON;

        BedrockModel model;
        try (Reader reader = Files.newBufferedReader(assets.resolve("models/bedrock/ak47.json"))) {
            model = new BedrockModel(gson.fromJson(reader, BedrockModelPOJO.class));
        }

        BedrockAnimationFile file;
        try (Reader reader = Files.newBufferedReader(assets.resolve("animations/ak47.animation.json"))) {
            file = gson.fromJson(reader, BedrockAnimationFile.class);
        }
        List<BedrockAnimation> animations = BedrockAnimation.createAnimation(file, model);
        System.out.println("解析出动画 " + animations.size() + " 条: "
                + animations.stream().map(BedrockAnimation::getName).toList());
        if (animations.isEmpty()) {
            System.out.println("[fail] 动画文件里没有任何动画");
            System.exit(1);
        }

        // 挑一条真正有运动轨迹的动画：开火有后坐力位移，最适合判断「有没有动」。
        // static_idle 这类静态姿势时长是 0，用它做判据会得到「没动」的假结论。
        BedrockAnimation animation = animations.stream()
                .filter(a -> a.getName().equals("shoot"))
                .findFirst()
                .orElseGet(() -> animations.stream()
                        .filter(a -> a.getSpecifiedEndTimeS() > 0.05F)
                        .findFirst().orElse(animations.get(0)));
        float lengthS = animation.getSpecifiedEndTimeS();
        System.out.printf("第一条动画 %s，时长 %.3f 秒%n", animation.getName(), lengthS);

        long maxNanos = Math.max(1L, (long) (lengthS * 1_000_000_000L));
        AnimationContext context = new AnimationContext(maxNanos);
        AnimationRunner runner = new AnimationRunner(animation, context);

        boolean anyMoved = false;
        float[] previous = null;
        for (float t : new float[]{0.0F, 0.05F, 0.15F, 0.3F, 0.6F}) {
            long progress = (long) (t * maxNanos);
            context.setProgress(progress);
            Pose pose = runner.evaluate();
            float maxDelta = 0.0F;
            for (BoneTransform transform : pose.getBoneTransforms()) {
                maxDelta = Math.max(maxDelta, Math.abs(transform.translation().x())
                        + Math.abs(transform.translation().y())
                        + Math.abs(transform.translation().z()));
            }
            float[] signature = signatureOf(pose);
            float diff = previous == null ? 0.0F : diff(previous, signature);
            System.out.printf("  t=%.2fs  骨骼数 %d  最大平移 %7.3f  与上一帧差异 %.5f%n",
                    t, count(pose), maxDelta, diff);
            if (diff > 1e-3F) {
                anyMoved = true;
            }
            previous = signature;
            model.applyPose(pose);
        }

        if (!anyMoved) {
            System.out.println("[fail] 所有采样点的骨骼都没有位移，动画求值没有生效");
            System.exit(1);
        }
        System.out.println("[ok] 动画求值链路可用：时间轴 → Pose → 骨骼变换");
    }

    /** 把 Pose 压成一段浮点签名（每个骨骼的平移+旋转分量），用于比较两帧差异。 */
    private static float[] signatureOf(Pose pose) {
        java.util.List<Float> values = new java.util.ArrayList<>();
        for (BoneTransform transform : pose.getBoneTransforms()) {
            values.add(transform.translation().x());
            values.add(transform.translation().y());
            values.add(transform.translation().z());
            org.joml.Quaternionfc rotation = transform.rotation().asQuaternion();
            values.add(rotation.x());
            values.add(rotation.y());
            values.add(rotation.z());
            values.add(rotation.w());
        }
        float[] array = new float[values.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private static float diff(float[] a, float[] b) {
        float max = 0.0F;
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            max = Math.max(max, Math.abs(a[i] - b[i]));
        }
        return max;
    }

    private static int count(Pose pose) {
        int n = 0;
        for (BoneTransform ignored : pose.getBoneTransforms()) {
            n++;
        }
        return n;
    }
}
