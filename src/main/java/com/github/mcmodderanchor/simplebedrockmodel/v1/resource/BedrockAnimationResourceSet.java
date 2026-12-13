package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockAnimationFile;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基岩版动画资源集。与 {@link BedrockModelResourceSet} 同因同解：不挂在原版重载链上，
 * 由客户端自己 {@link #bind}，只索引文件名，解析推迟到首次取用。
 *
 * <p>动画 id 是文件相对路径去掉 {@code .animation.json}：
 * {@code animations/ak47.animation.json} → {@code tacz:ak47}，与 display json 的 {@code "animation"} 一致。</p>
 */
public class BedrockAnimationResourceSet {
    private static final String DIR = "animations";
    private static final String SUFFIX = ".animation.json";

    public static final BedrockAnimationResourceSet INSTANCE = new BedrockAnimationResourceSet();

    private volatile Map<Identifier, Identifier> fileIndex = Collections.emptyMap();
    private volatile ResourceManager resources;
    private final Map<Identifier, List<BedrockAnimation>> animationCache = new ConcurrentHashMap<>();

    private BedrockAnimationResourceSet() {
    }

    public static BedrockAnimationResourceSet getInstance() {
        return INSTANCE;
    }

    public void bind(ResourceManager resourceManager) {
        this.resources = resourceManager;
        this.animationCache.clear();
        Map<Identifier, Identifier> index = new HashMap<>();
        try {
            for (Identifier file : resourceManager.listResources(DIR, id -> id.getPath().endsWith(SUFFIX)).keySet()) {
                Identifier id = toAnimationId(file);
                if (id != null) {
                    index.put(id, file);
                }
            }
        } catch (Throwable t) {
            SimpleBedrockModel.LOGGER.error("基岩动画索引失败", t);
        }
        this.fileIndex = index;
        SimpleBedrockModel.LOGGER.info("基岩动画索引: {}（解析推迟到首次使用）", index.size());
    }

    private static Identifier toAnimationId(Identifier file) {
        String path = file.getPath();
        if (!path.startsWith(DIR + "/") || !path.endsWith(SUFFIX)) {
            return null;
        }
        return Identifier.fromNamespaceAndPath(file.getNamespace(),
                path.substring(DIR.length() + 1, path.length() - SUFFIX.length()));
    }

    @javax.annotation.Nullable
    public List<BedrockAnimation> getAnimations(Identifier location) {
        List<BedrockAnimation> baked = animationCache.get(location);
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
                BedrockAnimationFile pojo = RawResourceLoaders.CLIENT_ONLY_LOADER.load(stream, BedrockAnimationFile.class);
                if (pojo == null) {
                    return null;
                }
                // 骨骼索引允许为空：动画按名字驱动骨骼，查不到就原地跳过该骨骼。
                List<BedrockAnimation> list = BedrockAnimation.createAnimation(pojo, null);
                List<BedrockAnimation> existing = animationCache.putIfAbsent(location, list);
                return existing == null ? list : existing;
            }
        } catch (Exception e) {
            SimpleBedrockModel.LOGGER.error("Failed to load bedrock animation: {}", file, e);
            return null;
        }
    }

    public Map<Identifier, List<BedrockAnimation>> getAllAnimations() {
        return Collections.unmodifiableMap(animationCache);
    }
}
