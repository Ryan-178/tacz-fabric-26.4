package com.tacz.guns.crafting;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.GunMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作台配方表。
 *
 * <p>数据源是 {@code assets/tacz/recipes/**}{@code /*.json}（26.4 转换后的工作台配方）。服务端与客户端各加载一份：
 * 服务端负责校验与扣材料，客户端负责把配方列表画出来。</p>
 */
public final class GunSmithTableRecipeManager {
    private static volatile List<GunSmithTableRecipe> recipes = List.of();
    private static volatile Map<Identifier, GunSmithTableRecipe> byId = Map.of();

    private GunSmithTableRecipeManager() {
    }

    public static List<GunSmithTableRecipe> getAll() {
        return recipes;
    }

    public static GunSmithTableRecipe byId(Identifier id) {
        return byId.get(id);
    }

    /** 某个分类下的配方。 */
    public static List<GunSmithTableRecipe> byTab(Identifier tab) {
        List<GunSmithTableRecipe> result = new ArrayList<>();
        for (GunSmithTableRecipe recipe : recipes) {
            if (tab == null || tab.equals(recipe.getTab())) {
                result.add(recipe);
            }
        }
        return result;
    }

    /** 全部出现过的分类，按首次出现顺序。 */
    public static List<Identifier> getTabs() {
        List<Identifier> tabs = new ArrayList<>();
        for (GunSmithTableRecipe recipe : recipes) {
            Identifier tab = recipe.getTab();
            if (tab != null && !tabs.contains(tab)) {
                tabs.add(tab);
            }
        }
        return tabs;
    }

    /** 从资源管理器重新加载全部配方。 */
    public static void reload(net.minecraft.server.packs.resources.ResourceManager resources) {
        Map<Identifier, GunSmithTableRecipe> loaded = new LinkedHashMap<>();
        // 客户端 ResourceManager 只暴露 assets，服务端只暴露 data。两端各存一份同内容文件：
        // 客户端从 assets/<ns>/recipes 读取；服务端从 data/<ns>/gun_smith_recipes 读取，
        // 并把 id 前缀归一化回 recipes/，保证客户端点选的配方 id 在服务端 byId 能命中。
        java.util.Map<Identifier, Resource> files = new LinkedHashMap<>();
        files.putAll(resources.listResources("recipes", id -> id.getPath().endsWith(".json")));
        for (Map.Entry<Identifier, Resource> entry : resources.listResources("gun_smith_recipes",
                id -> id.getPath().endsWith(".json")).entrySet()) {
            Identifier raw = entry.getKey();
            String path = raw.getPath();
            if (path.startsWith("gun_smith_recipes/")) {
                path = "recipes/" + path.substring("gun_smith_recipes/".length());
            }
            files.putIfAbsent(Identifier.fromNamespaceAndPath(raw.getNamespace(), path), entry.getValue());
        }
        for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                JsonObject json = GsonUtil.CLIENT_GSON.fromJson(reader, JsonObject.class);
                GunSmithTableRecipe recipe = parse(entry.getKey(), json);
                if (recipe != null) {
                    loaded.put(entry.getKey(), recipe);
                }
            } catch (Exception e) {
                GunMod.LOGGER.warn("跳过无法解析的工作台配方 {}", entry.getKey(), e);
            }
        }
        recipes = List.copyOf(loaded.values());
        byId = Map.copyOf(loaded);
        GunMod.LOGGER.info("工作台配方已加载: {} 条", recipes.size());
    }

    public static void clear() {
        recipes = List.of();
        byId = Map.of();
    }

    private static GunSmithTableRecipe parse(Identifier fileId, JsonObject json) {
        if (json == null || !json.has("materials") || !json.has("result")) {
            return null;
        }
        List<TableMaterial> materials = new ArrayList<>();
        JsonArray array = json.getAsJsonArray("materials");
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject material = element.getAsJsonObject();
            int count = material.has("count") ? material.get("count").getAsInt() : 1;
            TableMaterial parsed = parseMaterial(material.get("item"), count);
            if (parsed != null) {
                materials.add(parsed);
            }
        }
        JsonObject resultJson = json.getAsJsonObject("result");
        String type = resultJson.has("type") ? resultJson.get("type").getAsString() : "";
        Identifier resultId = null;
        // 新格式（枪/弹/配件）：result.id；原版物品：result.item（字符串或带 components 的对象）。
        if (resultJson.has("id") && resultJson.get("id").isJsonPrimitive()) {
            resultId = Identifier.tryParse(resultJson.get("id").getAsString());
        } else if (resultJson.has("item")) {
            JsonElement itemElement = resultJson.get("item");
            if (itemElement.isJsonPrimitive()) {
                resultId = Identifier.tryParse(itemElement.getAsString());
            } else if (itemElement.isJsonObject()) {
                JsonObject itemObject = itemElement.getAsJsonObject();
                if (itemObject.has("item")) {
                    resultId = Identifier.tryParse(itemObject.get("item").getAsString());
                }
            }
            if (type.isEmpty()) {
                type = "item";
            }
        }
        int resultCount = resultJson.has("count") ? resultJson.get("count").getAsInt() : 1;
        Identifier group = resultJson.has("group")
                ? Identifier.tryParse(resultJson.get("group").getAsString()) : null;
        if (resultId == null) {
            return null;
        }
        JsonElement componentsJson = null;
        if (resultJson.has("components")) {
            componentsJson = resultJson.get("components");
        } else if (resultJson.has("item") && resultJson.get("item").isJsonObject()) {
            JsonObject itemObject = resultJson.getAsJsonObject("item");
            if (itemObject.has("components")) {
                componentsJson = itemObject.get("components");
            }
        }
        return new GunSmithTableRecipe(fileId, List.copyOf(materials),
                new TableResult(type, resultId, resultCount, group, TableResult.parseComponents(componentsJson)));
    }

    private static TableMaterial parseMaterial(JsonElement itemJson, int count) {
        if (itemJson == null) {
            return null;
        }
        if (itemJson.isJsonPrimitive()) {
            Item item = itemById(itemJson.getAsString());
            return item == null ? null : TableMaterial.ofItem(item, count);
        }
        if (!itemJson.isJsonObject()) {
            return null;
        }
        JsonObject object = itemJson.getAsJsonObject();
        if (object.has("tag")) {
            Identifier tagId = Identifier.tryParse(object.get("tag").getAsString());
            if (tagId == null) {
                return null;
            }
            // 枪包沿用 Forge 的标签命名（forge:ingots/copper），Fabric 环境里
            // 这些标签由本模组自带的兼容数据补齐，所以这里原样使用。
            return TableMaterial.ofTag(TagKey.create(BuiltInRegistries.ITEM.key(), tagId), count);
        }
        if (object.has("item")) {
            Item item = itemById(object.get("item").getAsString());
            return item == null ? null : TableMaterial.ofItem(item, count);
        }
        return null;
    }

    private static Item itemById(String id) {
        Identifier parsed = Identifier.tryParse(id);
        if (parsed == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getValue(parsed);
    }

    // ---------------------------------------------------------------- 材料校验

    /** 背包里够不够。 */
    public static boolean canCraft(Player player, GunSmithTableRecipe recipe) {
        if (recipe == null) {
            return false;
        }
        for (TableMaterial material : recipe.materials()) {
            if (countInInventory(player.getInventory(), material) < material.getCount()) {
                return false;
            }
        }
        return true;
    }

    private static int countInInventory(Inventory inventory, TableMaterial material) {
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (material.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** 扣材料；调用前必须先 {@link #canCraft} 通过。 */
    public static void consume(Player player, GunSmithTableRecipe recipe) {
        Inventory inventory = player.getInventory();
        for (TableMaterial material : recipe.materials()) {
            int remaining = material.getCount();
            for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!material.test(stack)) {
                    continue;
                }
                int taken = Math.min(stack.getCount(), remaining);
                stack.shrink(taken);
                remaining -= taken;
                if (stack.isEmpty()) {
                    inventory.setItem(slot, ItemStack.EMPTY);
                }
            }
        }
        inventory.setChanged();
    }
}
