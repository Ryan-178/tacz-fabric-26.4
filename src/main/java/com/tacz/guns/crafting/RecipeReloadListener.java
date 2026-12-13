package com.tacz.guns.crafting;

import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * 工作台配方的重载监听器。
 *
 * <p>配方放在 {@code data/tacz/recipes}，客户端也要读（界面要列出来），所以两端各注册一份：
 * 服务端挂在 {@code SERVER_DATA}，客户端挂在 {@code CLIENT_RESOURCES}。</p>
 */
public class RecipeReloadListener extends SimplePreparableReloadListener<Void>
        implements IdentifiableResourceReloadListener {

    private final Identifier id;

    public RecipeReloadListener(String path) {
        this.id = Identifier.fromNamespaceAndPath("tacz", path);
    }

    @Override
    public Identifier getFabricId() {
        return id;
    }

    @Override
    protected Void prepare(ResourceManager resources, ProfilerFiller profiler) {
        return null;
    }

    @Override
    protected void apply(Void unused, ResourceManager resources, ProfilerFiller profiler) {
        GunSmithTableRecipeManager.reload(resources);
    }
}
