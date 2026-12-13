package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.BedrockModelPOJO;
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
import java.util.Map;

/**
 * 基岩版模型资源集。
 *
 * <p>上游靠一张「模型 id → 处理器」的静态表，表由各模组在初始化时登记；这套迁移里没有任何
 * 地方登记过，所以 {@code INSTANCE} 一直是 null，客户端资源重载时一取就 NPE（启动崩溃）。
 * 这里改成<b>目录扫描</b>：直接扫 {@code assets/<ns>/geo_models/**.json}，文件相对路径就是
 * 模型 id（{@code geo_models/gun/ak47_geo.json} → {@code tacz:gun/ak47_geo}），与枪包
 * display json 里的 {@code "model"} 字段完全对应。玩家自己丢进来的枪包同样能被扫到，
 * 不依赖任何登记代码。</p>
 */
public class BedrockModelResourceSet extends SimplePreparableReloadListener<Map<Identifier, BedrockModelPOJO>> {
    private static final String DIR = "geo_models";
    private static final String SUFFIX = ".json";

    public static final BedrockModelResourceSet INSTANCE = new BedrockModelResourceSet();

    private final Map<Identifier, BedrockModel> modelCache = Maps.newHashMap();

    private BedrockModelResourceSet() {
    }

    public static BedrockModelResourceSet getInstance() {
        return INSTANCE;
    }

    @Override
    @NotNull
    @ParametersAreNonnullByDefault
    protected Map<Identifier, BedrockModelPOJO> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Identifier, BedrockModelPOJO> pojoMap = new HashMap<>();
        Map<Identifier, Resource> files = resourceManager.listResources(DIR, id -> id.getPath().endsWith(SUFFIX));
        files.forEach((file, resource) -> {
            Identifier id = toModelId(file);
            if (id == null) {
                return;
            }
            try (InputStream stream = resource.open()) {
                BedrockModelPOJO pojo = RawResourceLoaders.CLIENT_ONLY_LOADER.load(stream, BedrockModelPOJO.class);
                if (pojo != null) {
                    pojoMap.put(id, pojo);
                }
            } catch (Exception e) {
                SimpleBedrockModel.LOGGER.error("Failed to load bedrock model: {}", file, e);
            }
        });
        return pojoMap;
    }

    private static Identifier toModelId(Identifier file) {
        String path = file.getPath();
        if (!path.startsWith(DIR + "/") || !path.endsWith(SUFFIX)) {
            return null;
        }
        String stripped = path.substring(DIR.length() + 1, path.length() - SUFFIX.length());
        return Identifier.fromNamespaceAndPath(file.getNamespace(), stripped);
    }

    @Override
    @ParametersAreNonnullByDefault
    protected void apply(Map<Identifier, BedrockModelPOJO> pojoMap, ResourceManager resourceManager, ProfilerFiller profiler) {
        modelCache.clear();
        pojoMap.forEach((location, pojo) -> {
            try {
                modelCache.put(location, new BedrockModel(pojo));
            } catch (Exception e) {
                // 单个模型坏掉不应该让整包模型全部加载失败。
                SimpleBedrockModel.LOGGER.error("Failed to bake bedrock model: {}", location, e);
            }
        });
        SimpleBedrockModel.LOGGER.info("基岩模型已加载: {}", modelCache.size());
    }

    public BedrockModel getModel(Identifier location) {
        return modelCache.get(location);
    }

    @UnmodifiableView
    public Map<Identifier, BedrockModel> getAllModels() {
        return Collections.unmodifiableMap(modelCache);
    }
}
