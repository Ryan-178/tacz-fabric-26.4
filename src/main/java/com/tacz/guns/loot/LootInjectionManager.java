package com.tacz.guns.loot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import com.tacz.guns.GunMod;
import com.tacz.guns.util.ResourceScanner;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TACZ 战利品注入 {@code data/<ns>/tacz_loot_injectors/*.json} 的 26.4 实现。
 *
 * <p>1.20.1 用 Forge 的全局 LootModifier 注入战利品表；Fabric 26.4 没有这套机制，
 * 这里在服务端资源重载时扫描枪包中的注入文件，并在 {@code LootTableEvents.MODIFY_DROPS}
 * 里把对应注入池的产出追加到掉落列表。</p>
 *
 * <p>注入文件沿用旧格式（{@code loot_tables} + 旧版 {@code pools}/{@code functions}/{@code set_nbt}），
 * 加载时自动改写成 26.4 格式：{@code functions}→{@code modifier}，
 * {@code set_nbt}→{@code set_components}（写进 {@code tacz:gun_data} 组件）。</p>
 */
public class LootInjectionManager extends SimplePreparableReloadListener<Map<Identifier, LootInjectionManager.Injection>>
        implements IdentifiableResourceReloadListener {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("tacz", "loot_injection_manager");
    private static final Gson GSON = new GsonBuilder().create();
    private static final FileToIdConverter CONVERTER = FileToIdConverter.json("tacz_loot_injectors");

    private static volatile Map<Identifier, Injection> injections = Map.of();
    private static final Map<Identifier, LootTable> PARSED_CACHE = new ConcurrentHashMap<>();

    public record Injection(List<Identifier> targets, JsonObject lootTableJson) {
    }

    @Override
    public Identifier getFabricId() {
        return ID;
    }

    @Override
    protected Map<Identifier, Injection> prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<Identifier, JsonElement> raw = ResourceScanner.scanDirectory(resources, CONVERTER, GSON);
        Map<Identifier, Injection> result = new java.util.HashMap<>();
        for (Map.Entry<Identifier, JsonElement> entry : raw.entrySet()) {
            try {
                JsonObject object = entry.getValue().getAsJsonObject();
                List<Identifier> targets = readTargets(entry.getKey(), object);
                JsonObject converted = convertTo264(entry.getKey(), object);
                result.put(entry.getKey(), new Injection(targets, converted));
            } catch (RuntimeException e) {
                GunMod.LOGGER.error("[TACZ] 战利品注入文件 {} 解析失败: {}", entry.getKey(), e.toString());
            }
        }
        return result;
    }

    @Override
    protected void apply(Map<Identifier, Injection> prepared, ResourceManager resources, ProfilerFiller profiler) {
        injections = Map.copyOf(prepared);
        PARSED_CACHE.clear();
        if (!prepared.isEmpty()) {
            GunMod.LOGGER.info("[TACZ] 已加载 {} 个战利品注入文件", prepared.size());
        }
    }

    private static List<Identifier> readTargets(Identifier fileId, JsonObject object) {
        List<Identifier> targets = new ArrayList<>();
        if (object.has("loot_tables") && object.get("loot_tables").isJsonArray()) {
            for (JsonElement element : object.getAsJsonArray("loot_tables")) {
                targets.add(Identifier.parse(element.getAsString()));
            }
        } else if (object.has("loot_table")) {
            targets.add(Identifier.parse(object.get("loot_table").getAsString()));
        } else {
            throw new JsonParseException("Loot injection " + fileId + " must define loot_table or loot_tables");
        }
        if (targets.isEmpty()) {
            throw new JsonParseException("Loot injection " + fileId + " has empty loot_tables");
        }
        return List.copyOf(targets);
    }

    /** 把 1.20.1 风格的注入表转成 26.4 loot table JSON。已是新格式的字段保持原样。 */
    public static JsonObject convertTo264(Identifier fileId, JsonObject source) {
        JsonObject root = source.deepCopy();
        root.remove("loot_tables");
        root.remove("loot_table");
        if (!root.has("type")) {
            root.addProperty("type", "minecraft:chest");
        }
        if (root.has("pools")) {
            JsonArray pools = root.getAsJsonArray("pools");
            for (JsonElement poolElement : pools) {
                if (!poolElement.isJsonObject()) continue;
                JsonObject pool = poolElement.getAsJsonObject();
                if (pool.has("functions")) {
                    JsonElement modifiers = pool.remove("functions");
                    pool.add("modifier", convertFunctionList(fileId, modifiers));
                }
                if (pool.has("entries")) {
                    for (JsonElement entryElement : pool.getAsJsonArray("entries")) {
                        if (!entryElement.isJsonObject()) continue;
                        JsonObject entry = entryElement.getAsJsonObject();
                        if (entry.has("functions")) {
                            JsonElement modifiers = entry.remove("functions");
                            entry.add("modifier", convertFunctionList(fileId, modifiers));
                        }
                        if (entry.has("condition")) {
                            entry.add("condition", convertCondition(entry.get("condition")));
                        }
                    }
                }
                if (pool.has("condition")) {
                    pool.add("condition", convertCondition(pool.get("condition")));
                }
            }
        }
        return root;
    }

    private static JsonElement convertFunctionList(Identifier fileId, JsonElement functions) {
        if (functions.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement function : functions.getAsJsonArray()) {
                out.add(convertFunction(fileId, function));
            }
            return out;
        }
        return convertFunction(fileId, functions);
    }

    private static JsonElement convertFunction(Identifier fileId, JsonElement element) {
        if (!element.isJsonObject()) return element;
        JsonObject function = element.getAsJsonObject().deepCopy();
        String type = function.has("function") ? function.remove("function").getAsString()
                : function.has("type") ? function.get("type").getAsString() : "";
        if (function.has("conditions")) {
            function.add("condition", convertCondition(function.remove("conditions")));
        }
        if ("minecraft:set_nbt".equals(type)) {
            String snbt = function.has("tag") ? function.get("tag").getAsString() : "{}";
            CompoundTag tag;
            try {
                tag = TagParser.parseCompoundFully(snbt);
            } catch (Exception e) {
                throw new JsonParseException("Loot injection " + fileId + " has invalid set_nbt: " + snbt, e);
            }
            JsonElement jsonTag = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
            JsonObject components = new JsonObject();
            components.add("tacz:gun_data", jsonTag);
            JsonObject out = new JsonObject();
            out.addProperty("type", "minecraft:set_components");
            out.add("components", components);
            return out;
        }
        if ("minecraft:set_nbt".equals(function.has("type") ? function.get("type").getAsString() : "")) {
            return function;
        }
        function.addProperty("type", type);
        return function;
    }

    private static JsonElement convertCondition(JsonElement element) {
        if (element.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) {
                out.add(convertCondition(child));
            }
            return out;
        }
        if (!element.isJsonObject()) return element;
        JsonObject object = element.getAsJsonObject().deepCopy();
        if (object.has("condition") && !object.has("type")) {
            object.add("type", object.remove("condition"));
        }
        return object;
    }

    /** 在 LootTableEvents.MODIFY_DROPS 中调用。 */
    public static void modifyDrops(Holder<LootTable> tableHolder, LootContext context, List<ItemStack> drops) {
        Map<Identifier, Injection> current = injections;
        if (current.isEmpty()) {
            return;
        }
        var key = tableHolder.unwrapKey();
        if (key.isEmpty()) {
            return;
        }
        Identifier tableId = key.get().identifier();
        for (Injection injection : current.values()) {
            if (!injection.targets().contains(tableId)) {
                continue;
            }
            try {
                LootTable table = getParsedTable(injection, context.getLevel());
                if (table != null) {
                    table.getRandomItemsRaw(context, drops::add);
                }
            } catch (RuntimeException e) {
                GunMod.LOGGER.error("[TACZ] 战利品注入 {} -> {} 执行失败: {}", tableId, injection.targets(), e.toString());
            }
        }
    }

    private static LootTable getParsedTable(Injection injection, ServerLevel level) {
        Identifier cacheKey = Identifier.fromNamespaceAndPath("tacz",
                "injected_" + Integer.toHexString(injection.lootTableJson().hashCode()));
        LootTable cached = PARSED_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        HolderLookup.Provider registries = level.registryAccess();
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var result = LootTable.DIRECT_CODEC.parse(ops, injection.lootTableJson());
        result.error().ifPresent(err -> GunMod.LOGGER.error("[TACZ] 战利品注入表解析失败: {}", err.message()));
        LootTable parsed = result.result().orElse(null);
        if (parsed != null) {
            PARSED_CACHE.put(cacheKey, parsed);
        }
        return parsed;
    }
}