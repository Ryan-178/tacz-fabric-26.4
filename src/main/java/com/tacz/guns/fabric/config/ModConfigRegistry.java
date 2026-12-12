package com.tacz.guns.fabric.config;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/**
 * 替代 Forge 的 {@code ModLoadingContext.get().registerConfig(...)}：
 * 把三份配置挂到 {@code config/tacz-*.json}，并在 Mod 初始化阶段读盘。
 */
public final class ModConfigRegistry {
    public enum Type {
        COMMON("common"),
        SERVER("server"),
        CLIENT("client");

        private final String fileName;

        Type(String fileName) {
            this.fileName = fileName;
        }
    }

    private static final Map<Type, ModConfigSpec> SPECS = new EnumMap<>(Type.class);

    public static void register(Type type, ModConfigSpec spec) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("tacz-" + type.fileName + ".json");
        spec.attach(path);
        spec.load();
        // 与 Forge 行为对齐：首次启动时把默认值落盘，方便用户直接编辑
        if (!java.nio.file.Files.exists(path)) {
            spec.save();
        }
        SPECS.put(type, spec);
    }

    public static void saveAll() {
        SPECS.values().forEach(ModConfigSpec::save);
    }

    public static boolean isRegistered(Type type) {
        return SPECS.containsKey(type);
    }

    private ModConfigRegistry() {
    }
}
