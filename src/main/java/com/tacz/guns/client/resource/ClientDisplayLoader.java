package com.tacz.guns.client.resource;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.google.gson.JsonObject;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.client.resource.index.ClientIndexManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.BufferedReader;
import java.util.Map;

/**
 * 加载枪包的显示数据（{@code assets/tacz/display/guns/*_display.json}）。
 *
 * <p>文件名约定是 {@code <枪名>_display.json}，枪 id 就是 {@code tacz:<枪名>}。
 * 显示数据决定了一把枪用哪个模型、哪张贴图、哪些音效，缺了它枪能开枪但没声音、没外形。</p>
 */
public final class ClientDisplayLoader {
    private static final String DIR = "display/guns";
    private static final String SUFFIX = "_display.json";

    private ClientDisplayLoader() {
    }

    /** 资源重载后调用：把显示数据挂到对应的客户端枪索引上。 */
    public static int loadAll() {
        try {
            ClientAssetsManager.INSTANCE.reload(Minecraft.getInstance().getResourceManager());
        } catch (RuntimeException ignored) {
        }
        MODELS.clear();
        TEXTURES.clear();
        SLOTS.clear();
        int loaded = loadAll0();
        ClientIndexManager.putDisplays(MODELS, TEXTURES, SLOTS);
        com.tacz.guns.GunMod.LOGGER.info("display 表: models={} textures={} 枪显示数据={}", MODELS.size(), TEXTURES.size(), loaded);
        return loaded;
    }

    private static int loadAll0() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getResourceManager() == null) {
            return 0;
        }
        int loaded = 0;
        Map<Identifier, Resource> files = minecraft.getResourceManager()
                .listResources(DIR, id -> id.getPath().endsWith(SUFFIX));
        for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
            Identifier fileId = entry.getKey();
            String path = fileId.getPath();
            String name = path.substring(DIR.length() + 1, path.length() - SUFFIX.length());
            Identifier gunId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), name);
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                JsonObject json = GsonUtil.CLIENT_GSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    continue;
                }
                // 先登记到通用表：枪械索引在多人游戏里要等枪包同步才存在，
                // 但 display 文件是本地资源，不能因为索引还没到就把文件丢了。
                remember(gunId, json);
                // 同一份文件再登记一份「按 display id 索引」的实例：物品数据里可以写
                // displayId=tacz:ak47_display 指定皮肤，走的正是这条路径。
                GunDisplayInstance skin = new GunDisplayInstance();
                skin.readFrom(fileId, json);
                ClientIndexManager.putGunDisplay(
                        Identifier.fromNamespaceAndPath(fileId.getNamespace(),
                                path.substring(DIR.length() + 1, path.length() - ".json".length())),
                        skin);
                ClientGunIndex index = ClientIndexManager.getGun(gunId);
                if (index != null) {
                    index.getDefaultDisplay().readFrom(fileId, json);
                }
                loaded++;
            } catch (Exception ignored) {
                // 单个显示文件坏了只影响这一把枪的外观/音效。
            }
        }
        loadSimple("display/ammo", "_display.json");
        loadSimple("display/attachments", "_display.json");
        loadSimple("display/attachment_variants", "_display.json");
        loadSimple("display/slot_adapters", "_display.json");
        loadSimple("display/blocks", ".json");
        return loaded;
    }

    private static final Map<Identifier, Identifier> MODELS = new java.util.HashMap<>();
    private static final Map<Identifier, Identifier> TEXTURES = new java.util.HashMap<>();
    private static final Map<Identifier, Identifier> SLOTS = new java.util.HashMap<>();

    /** 从 display json 里取 model / texture 记进通用表。 */
    private static void remember(Identifier id, JsonObject json) {
        readId(json, "model").ifPresent(model -> MODELS.put(id, model));
        java.util.Optional<Identifier> texture = readId(json, "texture");
        if (texture.isEmpty()) {
            // 配件的 display 用 "slot" 指向物品栏里的图标（tacz:attachment/slot/...）。
            // 没有 3D 模型的配件就靠它显示，漏读会让这一类配件变成空白格子。
            texture = readId(json, "slot");
        }
        texture.ifPresent(value -> TEXTURES.put(id, value));
        readId(json, "slot").ifPresent(slot -> SLOTS.put(id, slot));
    }

    private static java.util.Optional<Identifier> readId(JsonObject json, String key) {
        com.google.gson.JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.ofNullable(Identifier.tryParse(element.getAsString()));
    }

    /** 弹药、配件、槽位适配器、方块的 display：{@code <dir>/<name>_display.json → ns:name}。 */
    private static void loadSimple(String dir, String suffix) {
        Map<Identifier, Resource> files = Minecraft.getInstance().getResourceManager()
                .listResources(dir, id -> id.getPath().endsWith(suffix));
        for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
            String path = entry.getKey().getPath();
            String name = path.substring(dir.length() + 1, path.length() - suffix.length());
            Identifier id = Identifier.fromNamespaceAndPath(entry.getKey().getNamespace(), name);
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                JsonObject json = GsonUtil.CLIENT_GSON.fromJson(reader, JsonObject.class);
                if (json != null) {
                    remember(id, json);
                    attachDisplay(id, json, entry.getKey());
                }
            } catch (Exception ignored) {
                // 单个文件坏了只影响这一项的外观。
            }
        }
    }

    /**
     * 把 display 挂到对应类型的客户端索引上。
     *
     * <p>只往通用表里塞 model/texture 是不够的：音效表、槽位图、开镜倍率都在
     * {@link GunDisplayInstance} 里，配件与弹药也必须有自己的实例，否则改装台、
     * HUD、准星拿到的永远是空数据。</p>
     */
    private static void attachDisplay(Identifier id, JsonObject json, Identifier sourceFile) {
        com.tacz.guns.client.resource.index.ClientAmmoIndex ammo = ClientIndexManager.getAmmo(id);
        if (ammo != null) {
            ammo.getDisplay().readFrom(sourceFile, json);
            return;
        }
        com.tacz.guns.client.resource.index.ClientAttachmentIndex attachment = ClientIndexManager.getAttachment(id);
        if (attachment != null) {
            attachment.getDisplay().readFrom(sourceFile, json);
            return;
        }
        com.tacz.guns.client.resource.index.ClientAttachmentVariantIndex variant =
                ClientIndexManager.getAttachmentVariant(id);
        if (variant != null) {
            variant.getDisplay().readFrom(sourceFile, json);
            return;
        }
        com.tacz.guns.client.resource.index.ClientSlotAdapterIndex adapter =
                ClientIndexManager.getSlotAdapter(id);
        if (adapter != null) {
            adapter.getDisplay().readFrom(sourceFile, json);
        }
    }
}
