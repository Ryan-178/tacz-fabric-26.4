package com.tacz.guns.resource;

import com.google.common.collect.ImmutableMap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.tacz.guns.api.vmlib.LuaGunLogicConstant;
import com.tacz.guns.api.vmlib.LuaLibrary;
import com.tacz.guns.resource.index.*;
import com.tacz.guns.resource.manager.*;
import com.tacz.guns.resource.network.CommonNetworkCache;
import com.tacz.guns.resource.network.DataType;
import com.tacz.guns.resource.pojo.AttachmentVariantIndexPOJO;
import com.tacz.guns.resource.pojo.SlotAdapterIndexPOJO;
import com.tacz.guns.resource.pojo.data.attachment.AttachmentData;
import com.tacz.guns.resource.pojo.data.attachment.SlotAdapterData;
import com.tacz.guns.resource.pojo.data.attachment.VariantData;
import com.tacz.guns.resource.pojo.data.block.BlockData;
import com.tacz.guns.resource.pojo.data.block.TabConfig;
import com.tacz.guns.resource.pojo.data.gun.BuiltInAttachment;
import com.tacz.guns.resource.pojo.data.gun.ExtraDamage;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.resource.pojo.data.gun.Ignite;
import com.tacz.guns.resource.serialize.*;
import com.tacz.guns.util.AllowAttachmentTagMatcher;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;
import org.luaj.vm2.LuaTable;

import java.util.*;
import java.util.function.Consumer;
public class CommonAssetsManager implements ICommonResourceProvider {
    private static CommonAssetsManager INSTANCE;
    public static final Gson GSON = new GsonBuilder()
            // 26.4 的 Identifier 不再能被 Gson 反射反序列化，必须显式给适配器。
            .registerTypeAdapter(net.minecraft.resources.Identifier.class,
                    new com.tacz.guns.resource.serialize.IdentifierSerializer())
            .registerTypeAdapter(Pair.class, new PairSerializer())
            .registerTypeAdapter(BuiltInAttachment.class, new BuiltInAttachmentSerializer())
            .registerTypeAdapter(ExtraDamage.DistanceDamagePair.class, new DistanceDamagePairSerializer())
            .registerTypeAdapter(Vec3.class, new Vec3Serializer())
            .registerTypeAdapter(Ignite.class, new IgniteSerializer())
            .registerTypeAdapter(CommonGunIndex.class, new CommonGunIndexSerializer())
            .registerTypeAdapter(CommonAmmoIndex.class, new CommonAmmoIndexSerializer())
            .registerTypeAdapter(CommonAttachmentIndex.class, new CommonAttachmentIndexSerializer())
            .registerTypeAdapter(CommonBlockIndex.class, new CommonBlockIndexSerializer())
            .registerTypeAdapter(TabConfig.class, new TabConfig.Deserializer())
            .create();

    private final List<INetworkCacheReloadListener> listeners = new ArrayList<>();
    private CommonDataManager<GunData> gunData;
    private CommonDataManager<AttachmentData> attachmentData;
    private CommonDataManager<VariantData> attachmentVariantData;
    private CommonDataManager<SlotAdapterData> slotAdapterData;
    private CommonDataManager<BlockData> blockData;
    private CommonDataManager<CommonAmmoIndex> ammoIndex;
    private CommonDataManager<CommonGunIndex> gunIndex;
    private CommonDataManager<CommonAttachmentIndex> attachmentIndex;
    private CommonDataManager<CommonAttachmentVariantIndex> attachmentVariantIndex;
    private CommonDataManager<CommonSlotAdapterIndex> slotAdapterIndex;
    private CommonDataManager<CommonBlockIndex> blockIndex;

    private AttachmentsTagManager attachmentsTagManager;
    List<LuaLibrary> libList = List.of(new LuaGunLogicConstant());
    private final ScriptManager scriptManager = new ScriptManager(new FileToIdConverter("scripts", ".lua"), libList);

    public void reloadAndRegister(Consumer<PreparableReloadListener> register) {
        // 这里会顺序重载，所以需要把index这种依赖data的放在后面
        gunData = register(new GunDataManager());
        attachmentData = register(new AttachmentDataManager());
        attachmentVariantData = register(new CommonDataManager<>(DataType.ATTACHMENT_VARIANT_DATA, VariantData.class, GSON, "data/attachment_variants", "AttachmentVariantDataLoader"));
        slotAdapterData = register(new CommonDataManager<>(DataType.SLOT_ADAPTER_DATA, SlotAdapterData.class, GSON, "data/slot_adapters", "SlotAdapterDataLoader"));
        attachmentsTagManager = register(new AttachmentsTagManager());
        blockData = register(new CommonDataManager<>(DataType.BLOCK_DATA, BlockData.class, GSON, "data/blocks", "BlockDataLoader"));
        register.accept(scriptManager);

        ammoIndex = register(new CommonDataManager<>(DataType.AMMO_INDEX, CommonAmmoIndex.class, GSON, "index/ammo", "AmmoIndexLoader"));
        gunIndex = register(new GunIndexManager());
        attachmentIndex = register(new CommonDataManager<>(DataType.ATTACHMENT_INDEX, CommonAttachmentIndex.class, GSON, "index/attachments", "AttachmentIndexLoader"));
        attachmentVariantIndex = register(new CommonDataManager<>(DataType.ATTACHMENT_VARIANT_INDEX, CommonAttachmentVariantIndex.class, GSON, "index/attachment_variants", "AttachmentVariantIndexLoader") {
            @Override
            protected CommonAttachmentVariantIndex parseJson(com.google.gson.JsonElement element) {
                return CommonAttachmentVariantIndex.getInstance(getGson().fromJson(element, AttachmentVariantIndexPOJO.class));
            }
        });
        slotAdapterIndex = register(new CommonDataManager<>(DataType.SLOT_ADAPTER_INDEX, CommonSlotAdapterIndex.class, GSON, "index/slot_adapters", "SlotAdapterIndexLoader") {
            @Override
            protected CommonSlotAdapterIndex parseJson(com.google.gson.JsonElement element) {
                return CommonSlotAdapterIndex.getInstance(getGson().fromJson(element, SlotAdapterIndexPOJO.class));
            }
        });
        blockIndex = register(new CommonDataManager<>(DataType.BLOCK_INDEX, CommonBlockIndex.class, GSON, "index/blocks", "BlockIndexLoader"));

        listeners.forEach(register);
    }

    /**
     * 客户端兜底：用客户端资源管理器（{@code assets/}）重建索引。
     *
     * @return 是否真的读到了枪
     */
    public static boolean reloadFromClient(net.minecraft.server.packs.resources.ResourceManager rm) {
        CommonAssetsManager self = INSTANCE;
        if (self == null) {
            return false;
        }
        return self.reloadFromClient0(rm);
    }

    private boolean reloadFromClient0(net.minecraft.server.packs.resources.ResourceManager rm) {
        if (rm == null || gunIndex == null) {
            return false;
        }
        // index 依赖 data（枪的 index 里写着 data 文件 id），必须先把 data 读进来。
        if (gunData != null) {
            gunData.reloadFrom(rm);
        }
        if (attachmentData != null) {
            attachmentData.reloadFrom(rm);
        }
        if (attachmentVariantData != null) {
            attachmentVariantData.reloadFrom(rm);
        }
        if (slotAdapterData != null) {
            slotAdapterData.reloadFrom(rm);
        }
        if (blockData != null) {
            blockData.reloadFrom(rm);
        }
        // 枪的 index 里引用的逻辑脚本必须在解析 index 之前就位，否则脚本字段会被判为 null。
        scriptManager.reloadFrom(rm);
        gunIndex.reloadFrom(rm);
        if (ammoIndex != null) {
            ammoIndex.reloadFrom(rm);
        }
        if (attachmentIndex != null) {
            attachmentIndex.reloadFrom(rm);
        }
        if (attachmentVariantIndex != null) {
            attachmentVariantIndex.reloadFrom(rm);
        }
        if (slotAdapterIndex != null) {
            slotAdapterIndex.reloadFrom(rm);
        }
        if (blockIndex != null) {
            blockIndex.reloadFrom(rm);
        }
        return !gunIndex.getAllData().isEmpty();
    }

    private <T extends INetworkCacheReloadListener> T register(T listener) {
        listeners.add(listener);
        return listener;
    }

    public Map<DataType, Map<Identifier, String>> getNetworkCache() {
        ImmutableMap.Builder<DataType, Map<Identifier, String>> builder = ImmutableMap.builder();
        for (INetworkCacheReloadListener listener : listeners) {
            // 某些 manager 在数据包缺失时可能没有缓存，跳过而不是抛 NPE。
            Map<Identifier, String> cache = listener.getNetworkCache();
            if (cache != null) {
                builder.put(listener.getType(), cache);
            }
        }
        return builder.build();
    }

    @Nullable
    @Override
    public GunData getGunData(Identifier id) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getGunData(id);
        if (networked != null) {
            return networked;
        }
        return gunData.getData(id);
    }

    @Nullable
    @Override
    public AttachmentData getAttachmentData(Identifier id) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAttachmentData(id);
        if (networked != null) {
            return networked;
        }
        return attachmentData.getData(id);
    }

    @Nullable
    @Override
    public VariantData getAttachmentVariantData(Identifier id) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAttachmentVariantData(id);
        if (networked != null) {
            return networked;
        }
        return attachmentVariantData.getData(id);
    }

    @Nullable
    @Override
    public SlotAdapterData getSlotAdapterData(Identifier id) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getSlotAdapterData(id);
        if (networked != null) {
            return networked;
        }
        return slotAdapterData.getData(id);
    }

    @Nullable
    @Override
    public BlockData getBlockData(Identifier id) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getBlockData(id);
        if (networked != null) {
            return networked;
        }
        return blockData.getData(id);
    }



    @Nullable
    @Override
    public CommonGunIndex getGunIndex(Identifier gunId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getGunIndex(gunId);
        if (networked != null) {
            return networked;
        }
        return gunIndex.getData(gunId);
    }

    @Override
    public Set<Map.Entry<Identifier, CommonGunIndex>> getAllGuns() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllGuns();
        if (!networked.isEmpty()) {
            return networked;
        }
        return gunIndex.getAllData().entrySet();
    }

    @Nullable
    @Override
    public CommonAmmoIndex getAmmoIndex(Identifier ammoId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAmmoIndex(ammoId);
        if (networked != null) {
            return networked;
        }
        return ammoIndex.getData(ammoId);
    }

    @Override
    public Set<Map.Entry<Identifier, CommonAmmoIndex>> getAllAmmos() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllAmmos();
        if (!networked.isEmpty()) {
            return networked;
        }
        return ammoIndex.getAllData().entrySet();
    }

    @Nullable
    @Override
    public CommonAttachmentIndex getAttachmentIndex(Identifier attachmentId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAttachmentIndex(attachmentId);
        if (networked != null) {
            return networked;
        }
        return attachmentIndex.getData(attachmentId);
    }

    @Nullable
    @Override
    public CommonAttachmentVariantIndex getAttachmentVariantIndex(Identifier variantId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAttachmentVariantIndex(variantId);
        if (networked != null) {
            return networked;
        }
        return attachmentVariantIndex.getData(variantId);
    }

    @Nullable
    @Override
    public CommonSlotAdapterIndex getSlotAdapterIndex(Identifier adapterId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getSlotAdapterIndex(adapterId);
        if (networked != null) {
            return networked;
        }
        return slotAdapterIndex.getData(adapterId);
    }

    @Override
    public Set<Map.Entry<Identifier, CommonAttachmentIndex>> getAllAttachments() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllAttachments();
        if (!networked.isEmpty()) {
            return networked;
        }
        return attachmentIndex.getAllData().entrySet();
    }

    @Override
    public Set<Map.Entry<Identifier, CommonAttachmentVariantIndex>> getAllAttachmentVariants() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllAttachmentVariants();
        if (!networked.isEmpty()) {
            return networked;
        }
        return attachmentVariantIndex.getAllData().entrySet();
    }

    @Override
    public Set<Map.Entry<Identifier, CommonSlotAdapterIndex>> getAllSlotAdapters() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllSlotAdapters();
        if (!networked.isEmpty()) {
            return networked;
        }
        return slotAdapterIndex.getAllData().entrySet();
    }

    @Override
    public LuaTable getScript(Identifier scriptId) {
        return scriptManager.getScript(scriptId);
    }

    @Nullable
    @Override
    public CommonBlockIndex getBlockIndex(Identifier blockId) {
        // 客户端收到服务端枪包后，网络缓存优先于本地内置资源包。
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getBlockIndex(blockId);
        if (networked != null) {
            return networked;
        }
        return blockIndex.getData(blockId);
    }

    @Override
    public Set<Map.Entry<Identifier, CommonBlockIndex>> getAllBlocks() {
        var networked = com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getAllBlocks();
        if (!networked.isEmpty()) {
            return networked;
        }
        return blockIndex.getAllData().entrySet();
    }

    @Override
    public Set<String> getAttachmentTags(Identifier registryName) {
        return attachmentsTagManager.getAttachmentTags(registryName);
    }

    @Override
    public Set<String> getAllowAttachmentTags(Identifier registryName) {
        return attachmentsTagManager.getAllowAttachmentTags(registryName);
    }

    /**
     * 获取实例<br/>
     * 实例仅当内置服务器/专用服务器启动时才会被创建<br/>
     * 当客户端正连接到多人游戏时，该方法将返回 null
     * @return CommonAssetsManger实例
     */
    @Nullable
    public static CommonAssetsManager getInstance() {
        return INSTANCE;
    }

    public static void clearInstance() {
        INSTANCE = null;
    }

    /**
     * 根据当前环境选择合适的缓存<br/>
     * 当前环境为单人游戏或多人游戏的服务端时，返回CommonAssetsManger实例<br/>
     * 当前环境为多人游戏的客户端时，返回CommonNetworkCache实例
     * @return ICommonResourceProvider实例
     */
    public static ICommonResourceProvider get() {
        return INSTANCE == null ? CommonNetworkCache.INSTANCE : INSTANCE;
    }
    /**
     * Fabric 侧：把全部枪包监听器挂到服务端数据重载上（替代 Forge 的 AddReloadListenerEvent）。
     *
     * <p>1.20.1 只有服务端解析索引，客户端靠 {@code ServerMessageSyncGunPack} 把 JSON 传过去。
     * 26.4 + Fabric 不需要那条路：枪包作为内置数据包在两侧都会被挂载，
     * 客户端本地重载一次就有同样的索引，省掉一整条同步协议（也省掉它的一致性问题）。</p>
     *
     * <p>监听器之间是顺序依赖的（index 依赖 data），{@code reloadAndRegister} 内部会保证顺序，
     * 但 Fabric 的 {@code ResourceManagerHelper} 只保证「注册顺序 = 调用顺序」，
     * 所以这里一次性把这批监听器注册成同一个复合监听器，避免被别的模组插队打乱。</p>
     */
    public static void registerFabricListeners() {
        CommonAssetsManager manager = new CommonAssetsManager();
        INSTANCE = manager;

        var helper = net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(
                net.minecraft.server.packs.PackType.SERVER_DATA);

        // 收集 reloadAndRegister 产生的所有监听器，再包成一个带 Fabric id 的复合监听器。
        java.util.List<net.minecraft.server.packs.resources.PreparableReloadListener> collected = new java.util.ArrayList<>();
        manager.reloadAndRegister(collected::add);

        // 工作台配方与枪包资源同源（都在 data 包），单独挂一个监听器便于客户端复用。
        helper.registerReloadListener(new com.tacz.guns.crafting.RecipeReloadListener("recipes_server"));
        // 枪包战利品注入（data/<ns>/tacz_loot_injectors）。
        helper.registerReloadListener(new com.tacz.guns.loot.LootInjectionManager());

        helper.registerReloadListener(new net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener() {
            @Override
            public net.minecraft.resources.Identifier getFabricId() {
                return net.minecraft.resources.Identifier.fromNamespaceAndPath("tacz", "gun_pack");
            }

            @Override
            public java.util.concurrent.CompletableFuture<Void> reload(
                    net.minecraft.server.packs.resources.PreparableReloadListener.SharedState sharedState,
                    java.util.concurrent.Executor backgroundExecutor,
                    net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier barrier,
                    java.util.concurrent.Executor gameExecutor) {
                // 枪包的监听器之间是强顺序依赖（index 要读 data 的解析结果），所以必须串行。
                //
                // 两个必须遵守的点（之前都踩过，直接表现为服务器卡死在
                // MinecraftServer.Main 的 blockUntilDone 上，所有 Worker 线程空闲）：
                // 1) 不能忘掉外层 barrier.wait()：SimpleReloadInstance 用它给每个 listener 计数，
                //    少调一次整个 reload 的 allDone 永远不会完成。
                // 2) 子监听器的线程池传 Runnable::run 原地执行，顺序才有保证，也不会在池里互等。
                return barrier.wait(null).thenCompose(ignored -> {
                    net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier serialBarrier =
                            new net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier() {
                                @Override
                                public <T> java.util.concurrent.CompletableFuture<T> wait(T value) {
                                    return java.util.concurrent.CompletableFuture.completedFuture(value);
                                }
                            };
                    for (net.minecraft.server.packs.resources.PreparableReloadListener listener : collected) {
                        listener.reload(sharedState, Runnable::run, serialBarrier, Runnable::run).join();
                    }
                    // 数据换了，之前打包好的枪包分片作废。
                    com.tacz.guns.resource.network.GunPackSyncSender.invalidate();
                    return java.util.concurrent.CompletableFuture.<Void>completedFuture(null);
                });
            }
        });
    }

    /** 服务端停止时清空（对应 Forge 的 ServerStoppedEvent）。 */
    public static void onServerStopped() {
        clearInstance();
    }

    public static void reloadAllPack() {
        // 26.4: 服务端资源重载通过 /reload 命令触发，这里保留入口供命令层调用
        net.minecraft.server.MinecraftServer server = com.tacz.guns.fabric.port.ServerHolder.get();
        if (server == null) {
            return;
        }
        PackRepository packrepository = server.getPackRepository();
        packrepository.reload();

        Collection<String> collection = packrepository.getSelectedIds();
        server.reloadResources(collection);
    }

    @Override
    public com.tacz.guns.resource.filter.RecipeFilter getRecipeFilter(net.minecraft.resources.Identifier id) {
        // 本地没有配方过滤器数据源，客户端只可能从服务端同步拿到。
        return com.tacz.guns.resource.network.CommonNetworkCache.INSTANCE.getRecipeFilter(id);
    }
}
