package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.CommonAssetsManager;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户端资源索引表。
 *
 * <p>数据源只有一个：{@link CommonAssetsManager}。它在资源重载时把枪包的 JSON 解析成索引，
 * 客户端再把这些索引包成带显示/动画信息的 {@link ClientGunIndex}。之前这里是一张恒空的表，
 * 导致客户端永远拿不到 {@code GunData}，射击链路在客户端第一步就断了。</p>
 *
 * <p>索引在每次 {@link #rebuild()} 时整体替换，避免重载后残留旧枪包的数据。</p>
 */
public final class ClientIndexManager {
    private static volatile Map<Identifier, ClientGunIndex> gunIndex = Map.of();

    /** 非枪械的显示数据：id → 模型 id。弹药、配件、槽位适配器、方块共用一张表。 */
    private static volatile Map<Identifier, Identifier> displayModels = Map.of();
    /** 非枪械的显示数据：id → display 里写的贴图 id（相对 textures/ 的路径）。 */
    private static volatile Map<Identifier, Identifier> displayTextures = Map.of();

    private ClientIndexManager() {
    }

    public static void putDisplays(Map<Identifier, Identifier> models, Map<Identifier, Identifier> textures) {
        displayModels = Map.copyOf(models);
        displayTextures = Map.copyOf(textures);
    }

    public static Identifier getDisplayModel(Identifier id) {
        return id == null ? null : displayModels.get(id);
    }

    public static Identifier getDisplayTexture(Identifier id) {
        return id == null ? null : displayTextures.get(id);
    }

    /** 从服务端索引重建客户端索引；资源重载与登录完成后各调一次。 */
    public static void rebuild() {
        com.tacz.guns.resource.ICommonResourceProvider assets = CommonAssetsManager.get();
        if (assets == null) {
            gunIndex = Map.of();
            return;
        }
        Map<Identifier, ClientGunIndex> rebuilt = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonGunIndex> entry : assets.getAllGuns()) {
            rebuilt.put(entry.getKey(), new ClientGunIndex(entry.getKey(), entry.getValue()));
        }
        gunIndex = Map.copyOf(rebuilt);
    }

    public static ClientGunIndex getGun(Identifier id) {
        return id == null ? null : gunIndex.get(id);
    }

    public static Collection<ClientGunIndex> getAllGuns() {
        return gunIndex.values();
    }

    public static java.util.Set<Map.Entry<Identifier, ClientGunIndex>> getAllGunEntries() {
        return gunIndex.entrySet();
    }

    public static ClientAmmoIndex getAmmo(Identifier id) {
        return null;
    }

    public static ClientAttachmentIndex getAttachment(Identifier id) {
        return null;
    }

    public static ClientAttachmentVariantIndex getAttachmentVariant(Identifier id) {
        return null;
    }

    public static ClientSlotAdapterIndex getSlotAdapter(Identifier id) {
        return null;
    }

    public static ClientBlockIndex getBlock(Identifier id) {
        return null;
    }

    public static Collection<ClientAmmoIndex> getAllAmmo() {
        return java.util.List.of();
    }

    public static Collection<ClientAttachmentIndex> getAllAttachments() {
        return java.util.List.of();
    }

    public static Collection<ClientAttachmentVariantIndex> getAllAttachmentVariants() {
        return java.util.List.of();
    }

    public static Collection<ClientSlotAdapterIndex> getAllSlotAdapters() {
        return java.util.List.of();
    }

    public static java.util.Set<Map.Entry<Identifier, ClientAmmoIndex>> getAllAmmoEntries() {
        return java.util.Set.of();
    }

    public static java.util.Set<Map.Entry<Identifier, ClientAttachmentIndex>> getAllAttachmentEntries() {
        return java.util.Set.of();
    }

    public static java.util.Set<Map.Entry<Identifier, ClientAttachmentVariantIndex>> getAllAttachmentVariantEntries() {
        return java.util.Set.of();
    }

    public static java.util.Set<Map.Entry<Identifier, ClientSlotAdapterIndex>> getAllSlotAdapterEntries() {
        return java.util.Set.of();
    }

    public static GunDisplayInstance getOrCreateGunDisplay(Identifier id) {
        ClientGunIndex index = getGun(id);
        return index == null ? null : index.getDefaultDisplay();
    }
}
