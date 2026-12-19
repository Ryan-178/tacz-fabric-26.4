import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockAnimationFile;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 无 GL 的基岩资源自检：把枪包里每个 geo_models/*.json 解析并烘焙成 BedrockModel，
 * 每个 animations/*.animation.json 解析成动画列表。客户端启动崩溃前先把数据层问题捞出来。
 */
public final class BedrockResourceCheck {
    public static void main(String[] args) throws Exception {
        Path modelDir = Paths.get(args[0]);
        Path animDir = Paths.get(args[1]);

        int ok = 0;
        int fail = 0;
        try (var stream = Files.walk(modelDir)) {
            for (Path p : stream.filter(x -> x.toString().endsWith(".json")).toList()) {
                try (Reader r = Files.newBufferedReader(p)) {
                    BedrockModelPOJO pojo = GsonUtil.CLIENT_GSON.fromJson(r, BedrockModelPOJO.class);
                    if (pojo == null) {
                        throw new IllegalStateException("pojo == null");
                    }
                    new BedrockModel(pojo);
                    ok++;
                } catch (Throwable t) {
                    fail++;
                    if (fail <= 10) {
                        System.out.println("MODEL FAIL " + p.getFileName() + " : " + t);
                    }
                }
            }
        }
        System.out.println("models ok=" + ok + " fail=" + fail);

        ok = 0;
        fail = 0;
        try (var stream = Files.walk(animDir)) {
            for (Path p : stream.filter(x -> x.toString().endsWith(".animation.json")).toList()) {
                try (Reader r = Files.newBufferedReader(p)) {
                    BedrockAnimationFile pojo = GsonUtil.CLIENT_GSON.fromJson(r, BedrockAnimationFile.class);
                    if (pojo == null) {
                        throw new IllegalStateException("pojo == null");
                    }
                    BedrockAnimation.createAnimation(pojo, null);
                    ok++;
                } catch (Throwable t) {
                    fail++;
                    if (fail <= 10) {
                        System.out.println("ANIM FAIL " + p.getFileName() + " : " + t);
                    }
                }
            }
        }
        System.out.println("animations ok=" + ok + " fail=" + fail);
    }
}
