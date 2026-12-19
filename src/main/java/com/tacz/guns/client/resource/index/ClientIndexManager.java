package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.CommonAssetsManager;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.resource.index.CommonAttachmentVariantIndex;
import com.tacz.guns.resource.index.CommonAmmoIndex;
import com.tacz.guns.resource.index.CommonBlockIndex;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.index.CommonSlotAdapterIndex;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 客户端资源索引表。
 *
 * <p>数据源只有一个：{@link CommonAssetsManager}。它在资源重载时把枪包的 JSON 解析成索引，
 * 客户端再把这些索引包成带显示/动画信息的 {@code ClientXxxIndex}。</p>
 *
 * <p>六套索引必须一起建：只建枪的话，弹药与配件的名字会掉回物品注册名
 * （屏幕上出现 {@code item.tacz.attchment} 这类未翻译 key），改装台也拿不到配件分类。</p>
 *
 * <p>索引在每次 {@link #rebuild()} 时整体替换，避免重载后残留旧枪包的数据。</p>
 */
public final class ClientIndexManager {
    private static volatile Map<Identifier, ClientGunIndex> gunIndex = Map.of();
    private static volatile Map<Identifier, ClientAmmoIndex> ammoIndex = Map.of();
    private static volatile Map<Identifier, ClientAttachmentIndex> attachmentIndex = Map.of();
    private static volatile Map<Identifier, ClientAttachmentVariantIndex> attachmentVariantIndex = Map.of();
    private static volatile Map<Identifier, ClientSlotAdapterIndex> slotAdapterIndex = Map.of();
    private static volatile Map<Identifier, ClientBlockIndex> blockIndex = Map.of();

    /** 非枪械的显示数据：id → 模型 id。弹药、配件、槽位适配器、方块共用一张表。 */
    private static volatile Map<Identifier, Identifier> displayModels = Map.of();
    /** 非枪械的显示数据：id → display 里写的贴图 id（相对 textures/ 的路径）。 */
    private static volatile Map<Identifier, Identifier> displayTextures = Map.of();
    /** 非枪械的显示数据：id → 物品栏槽位图（display 里的 "slot"）。 */
    private static volatile Map<Identifier, Identifier> displaySlots = Map.of();

    private ClientIndexManager() {
    }

    public static void putDisplays(Map<Identifier, Identifier> models, Map<Identifier, Identifier> textures,
                                   Map<Identifier, Identifier> slots) {
        displayModels = Map.copyOf(models);
        displayTextures = Map.copyOf(textures);
        displaySlots = Map.copyOf(slots);
    }

    public static Identifier getDisplayModel(Identifier id) {
        return id == null ? null : displayModels.get(id);
    }

    public static Identifier getDisplayTexture(Identifier id) {
        return id == null ? null : displayTextures.get(id);
    }

    /** 物品栏槽位图（display 的 "slot" 字段），平面图标用它。 */
    public static Identifier getDisplaySlot(Identifier id) {
        return id == null ? null : displaySlots.get(id);
    }

    /** 清空全部索引；资源重载或断开连接时调用，避免残留上一个枪包的数据。 */
    public static void clear() {
        gunIndex = Map.of();
        ammoIndex = Map.of();
        attachmentIndex = Map.of();
        attachmentVariantIndex = Map.of();
        slotAdapterIndex = Map.of();
        blockIndex = Map.of();
        GUN_DISPLAYS.clear();
    }

    /** 从服务端索引重建客户端索引；资源重载、登录完成、进世界补建各调一次。 */
    public static void rebuild() {
        com.tacz.guns.resource.ICommonResourceProvider assets = CommonAssetsManager.get();
        if (assets == null) {
            clear();
            return;
        }
        if (assets.getAllGuns().isEmpty()) {
            // 标题界面上 SERVER_DATA 还没起来，先用手边的 assets/index 把索引立起来，
            // 否则创造栏会是空的（枪、弹药、配件全都没有）。
            net.minecraft.server.packs.resources.ResourceManager rm =
                    net.minecraft.client.Minecraft.getInstance().getResourceManager();
            if (rm != null) {
                com.tacz.guns.resource.CommonAssetsManager.reloadFromClient(rm);
                assets = com.tacz.guns.resource.CommonAssetsManager.get();
            }
        }
        com.tacz.guns.GunMod.LOGGER.info("客户端索引数据源: {} 枪={} 弹药={} 配件={} 配件变体={} 槽位适配器={} 方块={}",
                assets.getClass().getSimpleName(), assets.getAllGuns().size(),
                assets.getAllAmmos().size(), assets.getAllAttachments().size(),
                assets.getAllAttachmentVariants().size(), assets.getAllSlotAdapters().size(),
                assets.getAllBlocks().size());

        Map<Identifier, ClientGunIndex> guns = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonGunIndex> entry : assets.getAllGuns()) {
            guns.put(entry.getKey(), new ClientGunIndex(entry.getKey(), entry.getValue()));
        }
        Map<Identifier, ClientAmmoIndex> ammo = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonAmmoIndex> entry : assets.getAllAmmos()) {
            ammo.put(entry.getKey(), new ClientAmmoIndex(entry.getKey(), entry.getValue()));
        }
        Map<Identifier, ClientAttachmentIndex> attachments = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonAttachmentIndex> entry : assets.getAllAttachments()) {
            attachments.put(entry.getKey(), new ClientAttachmentIndex(entry.getKey(), entry.getValue()));
        }
        Map<Identifier, ClientAttachmentVariantIndex> variants = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonAttachmentVariantIndex> entry : assets.getAllAttachmentVariants()) {
            variants.put(entry.getKey(), new ClientAttachmentVariantIndex(entry.getKey(), entry.getValue()));
        }
        Map<Identifier, ClientSlotAdapterIndex> adapters = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonSlotAdapterIndex> entry : assets.getAllSlotAdapters()) {
            adapters.put(entry.getKey(), new ClientSlotAdapterIndex(entry.getKey(), entry.getValue()));
        }
        Map<Identifier, ClientBlockIndex> blocks = new LinkedHashMap<>();
        for (Map.Entry<Identifier, CommonBlockIndex> entry : assets.getAllBlocks()) {
            blocks.put(entry.getKey(), new ClientBlockIndex(entry.getKey(), entry.getValue()));
        }

        gunIndex = Map.copyOf(guns);
        ammoIndex = Map.copyOf(ammo);
        attachmentIndex = Map.copyOf(attachments);
        attachmentVariantIndex = Map.copyOf(variants);
        slotAdapterIndex = Map.copyOf(adapters);
        blockIndex = Map.copyOf(blocks);

    }

    /** 自定义 display（皮肤）实例表：display id（{@code tacz:ak47_display}）→ 实例。 */
    private static final Map<Identifier, GunDisplayInstance> GUN_DISPLAYS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void putGunDisplay(Identifier displayId, GunDisplayInstance instance) {
        if (displayId != null && instance != null) {
            GUN_DISPLAYS.put(displayId, instance);
        }
    }

    /**
     * 取自定义 display 实例。
     *
     * <p>{@code displayId} 是物品数据里写的皮肤 id（{@code tacz:ak47_display}），
     * 对应文件 {@code assets/tacz/display/guns/ak47_display.json}。找不到就返回 null，
     * 调用方会退回这把枪的默认 display。</p>
     */
    public static GunDisplayInstance getOrCreateGunDisplay(Identifier displayId) {
        return displayId == null ? null : GUN_DISPLAYS.get(displayId);
    }

    public static ClientGunIndex getGun(Identifier id) {
        return id == null ? null : gunIndex.get(id);
    }

    public static ClientAmmoIndex getAmmo(Identifier id) {
        return id == null ? null : ammoIndex.get(id);
    }

    public static ClientAttachmentIndex getAttachment(Identifier id) {
        return id == null ? null : attachmentIndex.get(id);
    }

    public static ClientAttachmentVariantIndex getAttachmentVariant(Identifier id) {
        return id == null ? null : attachmentVariantIndex.get(id);
    }

    public static ClientSlotAdapterIndex getSlotAdapter(Identifier id) {
        return id == null ? null : slotAdapterIndex.get(id);
    }

    public static ClientBlockIndex getBlock(Identifier id) {
        return id == null ? null : blockIndex.get(id);
    }

    public static Collection<ClientGunIndex> getAllGuns() {
        return gunIndex.values();
    }

    public static Set<Map.Entry<Identifier, ClientGunIndex>> getAllGunEntries() {
        return gunIndex.entrySet();
    }

    public static Set<Map.Entry<Identifier, ClientAmmoIndex>> getAllAmmoEntries() {
        return ammoIndex.entrySet();
    }

    public static Set<Map.Entry<Identifier, ClientAttachmentIndex>> getAllAttachmentEntries() {
        return attachmentIndex.entrySet();
    }

    public static Set<Map.Entry<Identifier, ClientAttachmentVariantIndex>> getAllAttachmentVariantEntries() {
        return attachmentVariantIndex.entrySet();
    }

    public static Set<Map.Entry<Identifier, ClientSlotAdapterIndex>> getAllSlotAdapterEntries() {
        return slotAdapterIndex.entrySet();
    }

}
