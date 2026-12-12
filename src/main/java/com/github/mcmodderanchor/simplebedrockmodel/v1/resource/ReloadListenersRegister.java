package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

import com.github.mcmodderanchor.simplebedrockmodel.SimpleBedrockModel;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.concurrent.Executor;

/**
 * 26.4 / Fabric：模型与动画的重载监听器直接挂到资源管理器，不再经过 Forge 的事件总线。
 *
 * <p>Fabric 要求监听器带一个 id（{@link IdentifiableResourceReloadListener}），
 * 上游的 {@code SimplePreparableReloadListener} 没有，这里用包装补上。</p>
 */
public final class ReloadListenersRegister {
    private ReloadListenersRegister() {
    }

    public static void registerClient() {
        ResourceManagerHelper helper = ResourceManagerHelper.get(PackType.CLIENT_RESOURCES);
        helper.registerReloadListener(withId("bedrock_models", BedrockModelResourceSet.getInstance()));
        helper.registerReloadListener(withId("bedrock_animations", BedrockAnimationResourceSet.getInstance()));
    }

    public static void registerServer() {
        // 服务端不做渲染，模型与动画只在客户端资源重载时加载。
    }

    private static IdentifiableResourceReloadListener withId(String path, PreparableReloadListener listener) {
        Identifier id = SimpleBedrockModel.id(path);
        return new IdentifiableResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return id;
            }

            @Override
            public java.util.concurrent.CompletableFuture<Void> reload(SharedState sharedState, Executor executor,
                                                                     PreparationBarrier barrier, Executor gameExecutor) {
                return listener.reload(sharedState, executor, barrier, gameExecutor);
            }
        };
    }
}
