import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.google.gson.Gson;

import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 不依赖 OpenGL 的模型自检。
 *
 * <p>把 {@code models/bedrock} 下的所有 bedrock 几何文件读成 POJO、构造出 {@link BedrockModel}，
 * 打印骨骼数与包围盒。能跑通就说明「模型资源可解析、可烘焙」——这一步在没有显卡的环境里
 * 是唯一能验证 M5 的方式，剩下的只有贴图与光照，那些必须有 GL 才能看见。</p>
 */
public final class ModelCheck {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args.length > 0 ? args[0] : "src/main/resources/assets/tacz/models/bedrock");
        // 必须用库里的 CLIENT_GSON：CubesItem 的 uv 字段同时支持数组与逐面对象两种写法，
        // 靠注册的自定义反序列化器区分，裸 Gson 会在逐面 UV 的模型上报错。
        Gson gson = GsonUtil.CLIENT_GSON;
        List<String> failures = new ArrayList<>();
        int ok = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : stream) {
                String name = file.getFileName().toString();
                try (Reader reader = Files.newBufferedReader(file)) {
                    BedrockModelPOJO pojo = gson.fromJson(reader, BedrockModelPOJO.class);
                    if (pojo == null || (pojo.getGeometryModelNew() == null && pojo.getGeometryModelLegacy() == null)) {
                        failures.add(name + " -> 空 geometry");
                        continue;
                    }
                    BedrockModel model = new BedrockModel(pojo);
                    int bones = model.getBoneMap().size();
                    int cubes = model.getBoneIndexes().stream().mapToInt(b -> b.cubes.size()).sum();
                    if (bones == 0) {
                        failures.add(name + " -> 骨骼数为 0");
                        continue;
                    }
                    System.out.printf("[ok] %-24s 骨骼 %2d  立方体 %3d  包围盒 %s%n",
                            name, bones, cubes, model.getRenderBoundingBox());
                    ok++;
                } catch (Exception e) {
                    failures.add(name + " -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
        }
        System.out.printf("%n通过 %d 个，失败 %d 个%n", ok, failures.size());
        for (String failure : failures) {
            System.out.println("[fail] " + failure);
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }
}
