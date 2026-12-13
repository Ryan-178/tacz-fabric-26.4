package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockAnimationFile;
import com.google.common.collect.Maps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 基岩版动画资源集。
 *
 * <p>与 {@link BedrockModelResourceSet} 同因同解：上游那张「动画 id → 处理器」的登记表在本迁移里
 * 从来没有被填过，改成一并扫描 {@code assets/<ns>/animations/**.animation.json}，文件相对路径就是
 * 动画 id（{@code animations/ak47.animation.json} → {@code tacz:ak47}），与枪包 display json 里的
 * {@code "animation"} 字段一致。</p>
 */
public class BedrockAnimationResourceSet extends SimplePreparableReloadListener<Map<Identifier, BedrockAnimationFile>> {
    private static final String DIR = "animations";
    private static final String SUFFIX = ".animation.json";

    public static final BedrockAnimationResourceSet INSTANCE = new BedrockAnimationResourceSet();

    private final Map<Identifier, List<BedrockAnimation>> animationCache = Maps.newHashMap();

    private BedrockAnimationResourceSet() {
    }

    public static BedrockAnimationResourceSet getInstance() {
        return INSTANCE;
    }

    @Override
    @NotNull
    @ParametersAreNonnullByDefault
    protected Map<Identifier, BedrockAnimationFile> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Identifier, BedrockAnimationFile> pojoMap = new HashMap<>();
        Map<Identifier, Resource> files = resourceManager.listResources(DIR, id -> id.getPath().endsWith(SUFFIX));
        files.forEach((file, resource) -> {
            Identifier id = toAnimationId(file);
            if (id == null) {
                return;
            }
            try (InputStream stream = resource.open()) {
                BedrockAnimationFile pojo = RawResourceLoaders.CLIENT_ONLY_LOADER.load(stream, BedrockAnimationFile.class);
                if (pojo != null) {
                    pojoMap.put(id, pojo);
                }
            } catch (Exception e) {
                SimpleBedrockModel.LOGGER.error("Failed to load bedrock animation: {}", file, e);
            }
        });
        return pojoMap;
    }

    private static Identifier toAnimationId(Identifier file) {
        String path = file.getPath();
        if (!path.startsWith(DIR + "/") || !path.endsWith(SUFFIX)) {
            return null;
        }
        String stripped = path.substring(DIR.length() + 1, path.length() - SUFFIX.length());
        return Identifier.fromNamespaceAndPath(file.getNamespace(), stripped);
    }

    @Override
    @ParametersAreNonnullByDefault
    protected void apply(Map<Identifier, BedrockAnimationFile> pojoMap, ResourceManager resourceManager, ProfilerFiller profiler) {
        animationCache.clear();
        pojoMap.forEach((location, pojo) -> {
            try {
                // 骨骼索引允许为空：动画按名字驱动骨骼，查询不到就原地跳过该骨骼。
                animationCache.put(location, BedrockAnimation.createAnimation(pojo, null));
            } catch (Exception e) {
                SimpleBedrockModel.LOGGER.error("Failed to bake bedrock animation: {}", location, e);
            }
        });
        SimpleBedrockModel.LOGGER.info("基岩动画已加载: {}", animationCache.size());
    }

    public List<BedrockAnimation> getAnimations(Identifier location) {
        return animationCache.get(location);
    }

    @UnmodifiableView
    public Map<Identifier, List<BedrockAnimation>> getAllAnimations() {
        return Collections.unmodifiableMap(animationCache);
    }
}
