package com.tacz.guns.resource.pojo.data.recipe;

import com.google.gson.annotations.SerializedName;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 枪包里的配方过滤器（1.20.1 的 {@code RecipeFilter}）。
 *
 * <p>合成系统整体留到 M6 迁移，这里只保留数据结构，让资源加载链路能编译通过。</p>
 */
public class RecipeFilter {
    @SerializedName("type")
    private String type = "whitelist";
    @SerializedName("items")
    private List<String> items = List.of();

    public String getType() {
        return this.type;
    }

    @Nullable
    public List<String> getItems() {
        return this.items;
    }

    public boolean isWhitelist() {
        return "whitelist".equalsIgnoreCase(this.type);
    }
}
