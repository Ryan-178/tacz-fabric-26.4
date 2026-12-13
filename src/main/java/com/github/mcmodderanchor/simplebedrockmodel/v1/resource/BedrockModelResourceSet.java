package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基岩版模型资源集。
 *
 * <p><b>为什么是「只索引、不解析」</b>：这个监听器的 {@code prepare}/{@code apply} 跑在
 * {@code Minecraft.<init>} 资源重载里，主线程要等它们全部完成才会开始画第一帧。枪包里有
 * 327 个 geo 模型，实测全部解析 + 烘焙要 6–8 秒——那段时间窗口已经建好但一帧都没有，
 * 用户看到的就是纯黑屏（连 Mojang 图标都不出现）。所以这里只做文件名索引（毫秒级），
 * 真正读文件、解析、烘焙推迟到 {@link #getModel} 第一次被调用时，单个模型 10ms 量级。</p>
 *
 * <p>模型 id 就是文件相对路径：{@code geo_models/gun/ak47_geo.json} → {@code tacz:gun/ak47_geo}，
 * 与枪包 display json 里的 {@code "model"} 字段一致。直接扫目录而不是维护「id → 处理器」登记表，
 * 玩家自己丢进来的枪包不需要任何登记代码。</p>
 */
public class BedrockModelResourceSet extends SimplePreparableReloadListener<Map<Identifier, Identifier>> {
    private static final String DIR = "geo_models";
    private static final String SUFFIX = ".json";

    public static final BedrockModelResourceSet INSTANCE = new BedrockModelResourceSet();

    /** modelId → 文件 id。 */
    private volatile Map<Identifier, Identifier> fileIndex = Collections.emptyMap();
    private volatile ResourceManager resources;
    private final Map<Identifier, BedrockModel> modelCache = new ConcurrentHashMap<>();

    private BedrockModelResourceSet() {
    }

    public static BedrockModelResourceSet getInstance() {
        return INSTANCE;
    }

    @Override
    @NotNull
    @ParametersAreNonnullByDefault
    protected Map<Identifier, Identifier> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Identifier, Identifier> index = new HashMap<>();
        for (Identifier file : resourceManager.listResources(DIR, id -> id.getPath().endsWith(SUFFIX)).keySet()) {
            Identifier id = toModelId(file);
            if (id != null) {
                index.put(id, file);
            }
        }
        return index;
    }

    @Override
    @ParametersAreNonnullByDefault
    protected void apply(Map<Identifier, Identifier> index, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.resources = resourceManager;
        this.fileIndex = index;
        this.modelCache.clear();
        SimpleBedrockModel.LOGGER.info("基岩模型索引: {}（解析推迟到首次使用）", index.size());
    }

    private static Identifier toModelId(Identifier file) {
        String path = file.getPath();
        if (!path.startsWith(DIR + "/") || !path.endsWith(SUFFIX)) {
            return null;
        }
        return Identifier.fromNamespaceAndPath(file.getNamespace(),
                path.substring(DIR.length() + 1, path.length() - SUFFIX.length()));
    }

    /** 取模型；不存在或解析失败返回 null。首次调用会读文件并烘焙，之后走缓存。 */
    @javax.annotation.Nullable
    public BedrockModel getModel(Identifier location) {
        BedrockModel baked = modelCache.get(location);
        if (baked != null) {
            return baked;
        }
        ResourceManager rm = this.resources;
        Identifier file = this.fileIndex.get(location);
        if (rm == null || file == null) {
            return null;
        }
        Optional<Resource> resource = rm.getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream stream = resource.get().open()) {
            BedrockModelPOJO pojo = RawResourceLoaders.CLIENT_ONLY_LOADER.load(stream, BedrockModelPOJO.class);
            if (pojo == null) {
                return null;
            }
            BedrockModel model = new BedrockModel(pojo);
            BedrockModel existing = modelCache.putIfAbsent(location, model);
            return existing == null ? model : existing;
        } catch (Exception e) {
            // 单个模型坏掉不应该让整包模型全部加载失败。
            SimpleBedrockModel.LOGGER.error("Failed to load bedrock model: {}", file, e);
            return null;
        }
    }

    public Map<Identifier, BedrockModel> getAllModels() {
        return Collections.unmodifiableMap(modelCache);
    }

    /** 后台线程预热：避免第一次持枪时在渲染线程上做文件 IO。 */
    public void preloadAll() {
        for (Identifier id : this.fileIndex.keySet()) {
            getModel(id);
        }
        SimpleBedrockModel.LOGGER.info("基岩模型预热完成: {}", modelCache.size());
    }
}
