package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.Description;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基岩版模型资源集。
 *
 * <p><b>为什么不挂到 Fabric 的资源重载链上</b>：挂上去之后它就成了 {@code Minecraft.<init>} 里
 * {@code createReload(...)} 的一个环节，任何异常都会让<b>整个</b>资源重载失败——字体、音效、
 * GUI 纹理统统不 apply，表现为「标题界面空、没有声音、什么都点不动」。tacz 只是一个内容模组，
 * 没有任何理由拥有把原版资源一起拖死的能力。</p>
 *
 * <p>所以改成：客户端自己 {@link #bind}（在 {@code resourceManager} 就绪后的第一个 tick 里调），
 * 只做文件名索引（毫秒级）；真正读文件、解析、烘焙推迟到 {@link #getModel} 首次调用，
 * 单个模型 10ms 量级。启动期主线程一秒都不多占。</p>
 */
public class BedrockModelResourceSet {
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

    /**
     * 绑定资源管理器并重建文件名索引。资源重载后必须重新调用一次。
     * 任何异常都只影响本模组的模型，绝不外抛。
     */
    public void bind(ResourceManager resourceManager) {
        this.resources = resourceManager;
        this.modelCache.clear();
        Map<Identifier, Identifier> index = new HashMap<>();
        try {
            for (Identifier file : resourceManager.listResources(DIR, id -> id.getPath().endsWith(SUFFIX)).keySet()) {
                Identifier id = toModelId(file);
                if (id != null) {
                    index.put(id, file);
                }
            }
        } catch (Throwable t) {
            SimpleBedrockModel.LOGGER.error("基岩模型索引失败", t);
        }
        this.fileIndex = index;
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
        try {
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
            }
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
