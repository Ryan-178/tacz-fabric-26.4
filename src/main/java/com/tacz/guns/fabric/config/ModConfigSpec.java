package com.tacz.guns.fabric.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * 替代 Forge {@code ForgeConfigSpec} 的最小实现。
 *
 * <p>Forge 的配置系统（Builder / push / pop / define / defineInRange / ConfigValue）在 Fabric 上
 * 没有等价物，通常会用 Cloth Config 或 owo-lib 重写，但那会牵动所有读取配置的代码。
 * 这里选择“保持 API 形状不变、替换后端存储”，于是 1.20.1 的 14 个 Config 类只要换一行 import
 * （{@code net.minecraftforge.common.ForgeConfigSpec} → {@code com.tacz.guns.fabric.config.ModConfigSpec}）
 * 就能编译通过、行为一致：同样的键路径、同样的默认值、同样的 set/save 语义。</p>
 *
 * <p>存储格式从 TOML 改为 JSON（{@code config/tacz-common.json} 等），
 * 注释以 "_comment" 字段保留，便于人工阅读。</p>
 */
public final class ModConfigSpec {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Map<String, ValueSpec> values;
    private Path file;
    private boolean loaded;

    private ModConfigSpec(Map<String, ValueSpec> values) {
        this.values = values;
    }

    // ------------------------------------------------------------------
    // 值类型：与原 ForgeConfigSpec 的嵌套类同名，方便直接替换 import
    // ------------------------------------------------------------------

    public static class ConfigValue<T> {
        protected final ValueSpec spec;

        ConfigValue(ValueSpec spec) {
            this.spec = spec;
        }

        @SuppressWarnings("unchecked")
        public T get() {
            return (T) this.spec.value;
        }

        public void set(T value) {
            this.spec.value = value;
            this.spec.dirty = true;
        }

        public void save() {
            ModConfigRegistry.saveAll();
        }

        public String getPath() {
            return this.spec.path;
        }
    }

    public static final class IntValue extends ConfigValue<Integer> {
        IntValue(ValueSpec spec) {
            super(spec);
        }

        public int getAsInt() {
            return get();
        }
    }

    public static final class DoubleValue extends ConfigValue<Double> {
        DoubleValue(ValueSpec spec) {
            super(spec);
        }
    }

    public static final class BooleanValue extends ConfigValue<Boolean> {
        BooleanValue(ValueSpec spec) {
            super(spec);
        }
    }

    public static final class EnumValue<T extends Enum<T>> extends ConfigValue<T> {
        EnumValue(ValueSpec spec) {
            super(spec);
        }
    }

    static final class ValueSpec {
        final String path;
        final Object defaultValue;
        final List<String> comments;
        final Predicate<Object> validator;
        Object value;
        boolean dirty;

        ValueSpec(String path, Object defaultValue, List<String> comments, Predicate<Object> validator) {
            this.path = path;
            this.defaultValue = defaultValue;
            this.comments = comments;
            this.validator = validator;
            this.value = defaultValue;
        }
    }

    // ------------------------------------------------------------------
    // Builder
    // ------------------------------------------------------------------

    public static final class Builder {
        private final Map<String, ValueSpec> values = new LinkedHashMap<>();
        private final Deque<String> path = new ArrayDeque<>();
        private final List<String> pendingComments = new ArrayList<>();

        public Builder comment(String... comments) {
            this.pendingComments.clear();
            for (String comment : comments) {
                this.pendingComments.add(comment);
            }
            return this;
        }

        public Builder push(String node) {
            this.path.addLast(node);
            return this;
        }

        public Builder pop() {
            return pop(1);
        }

        public Builder pop(int count) {
            for (int i = 0; i < count && !this.path.isEmpty(); i++) {
                this.path.removeLast();
            }
            return this;
        }

        public BooleanValue define(String name, boolean defaultValue) {
            return new BooleanValue(add(name, defaultValue, Boolean.class, null));
        }

        public IntValue define(String name, int defaultValue) {
            return new IntValue(add(name, defaultValue, Integer.class, null));
        }

        public DoubleValue define(String name, double defaultValue) {
            return new DoubleValue(add(name, defaultValue, Double.class, null));
        }

        public ConfigValue<String> define(String name, String defaultValue) {
            return new ConfigValue<>(add(name, defaultValue, String.class, null));
        }

        /** Forge 的 {@code define(String, List<T>)} 重载：SyncConfig 用它声明字符串列表 / 二维列表。 */
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <T> ConfigValue<List<T>> define(String name, List<T> defaultValue) {
            ValueSpec spec = add(name, List.copyOf(defaultValue), List.class, value -> value instanceof List<?>);
            return (ConfigValue) new ConfigValue<>(spec);
        }

        public IntValue defineInRange(String name, int defaultValue, int min, int max) {
            int clamped = Math.max(min, Math.min(max, defaultValue));
            return new IntValue(add(name, clamped, Integer.class, value -> {
                if (!(value instanceof Integer i)) {
                    return false;
                }
                return i >= min && i <= max;
            }));
        }

        public DoubleValue defineInRange(String name, double defaultValue, double min, double max) {
            double clamped = Math.max(min, Math.min(max, defaultValue));
            return new DoubleValue(add(name, clamped, Double.class, value -> {
                if (!(value instanceof Double d)) {
                    return false;
                }
                return d >= min && d <= max;
            }));
        }

        public <T extends Enum<T>> EnumValue<T> defineEnum(String name, T defaultValue) {
            return new EnumValue<>(add(name, defaultValue, defaultValue.getDeclaringClass(), null));
        }

        /**
         * 对应 Forge 的 {@code defineListAllowEmpty}。Forge 的签名是
         * {@code (String name, List<? extends T> defaultList, Predicate<Object> validator)}；
         * 这里同时接受 Supplier 形式，方便 xyz 之类的场景。
         */
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <T> ConfigValue<List<? extends T>> defineListAllowEmpty(String name, List<? extends T> defaultList,
                                                                      Predicate<Object> validator) {
            ValueSpec spec = add(name, List.copyOf(defaultList), List.class, value -> {
                if (!(value instanceof List<?> list)) {
                    return false;
                }
                return validator == null || list.stream().allMatch(validator);
            });
            return (ConfigValue) new ConfigValue<>(spec);
        }

        public <T> ConfigValue<List<? extends T>> defineListAllowEmpty(String name, Supplier<? extends List<? extends T>> defaultSupplier,
                                                                      Predicate<Object> validator) {
            return defineListAllowEmpty(name, defaultSupplier.get(), validator);
        }

        public ModConfigSpec build() {
            this.pendingComments.clear();
            return new ModConfigSpec(this.values);
        }

        private ValueSpec add(String name, Object defaultValue, Class<?> type, Predicate<Object> validator) {
            String fullPath = this.path.isEmpty() ? name : String.join(".", this.path) + "." + name;
            if (this.values.containsKey(fullPath)) {
                throw new IllegalStateException("Duplicate config key " + fullPath);
            }
            ValueSpec spec = new ValueSpec(fullPath, defaultValue, List.copyOf(this.pendingComments), validator);
            this.values.put(fullPath, spec);
            this.pendingComments.clear();
            return spec;
        }
    }

    // ------------------------------------------------------------------
    // 读写
    // ------------------------------------------------------------------

    void attach(Path file) {
        this.file = file;
    }

    void load() {
        if (this.loaded) {
            return;
        }
        this.loaded = true;
        if (this.file == null || !Files.exists(this.file)) {
            return;
        }
        try {
            String json = Files.readString(this.file, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (ValueSpec spec : this.values.values()) {
                JsonElement element = root.get(spec.path);
                if (element == null || element.isJsonNull()) {
                    continue;
                }
                Object parsed = parse(spec, element);
                if (parsed != null && (spec.validator == null || spec.validator.test(parsed))) {
                    spec.value = parsed;
                }
            }
        } catch (Exception e) {
            com.tacz.guns.GunMod.LOGGER.error("Failed to read config {}", this.file, e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object parse(ValueSpec spec, JsonElement element) {
        try {
            if (spec.defaultValue instanceof Boolean) {
                return element.getAsBoolean();
            }
            if (spec.defaultValue instanceof Integer) {
                return element.getAsInt();
            }
            if (spec.defaultValue instanceof Double) {
                return element.getAsDouble();
            }
            if (spec.defaultValue instanceof String) {
                return element.getAsString();
            }
            if (spec.defaultValue instanceof Enum<?> e) {
                return Enum.valueOf((Class<? extends Enum>) e.getDeclaringClass(), element.getAsString());
            }
            if (spec.defaultValue instanceof List<?>) {
                List<String> list = new ArrayList<>();
                element.getAsJsonArray().forEach(e -> list.add(e.getAsString()));
                return list;
            }
        } catch (Exception ignored) {
            // 类型不匹配时回落到默认值
        }
        return null;
    }

    void save() {
        if (this.file == null) {
            return;
        }
        JsonObject root = new JsonObject();
        for (ValueSpec spec : this.values.values()) {
            if (!spec.comments.isEmpty()) {
                root.addProperty(spec.path + "._comment", String.join(" ", spec.comments));
            }
            Object value = spec.value;
            if (value instanceof Boolean b) {
                root.addProperty(spec.path, b);
            } else if (value instanceof Number n) {
                root.addProperty(spec.path, n);
            } else if (value instanceof Enum<?> e) {
                root.addProperty(spec.path, e.name());
            } else if (value instanceof String s) {
                root.addProperty(spec.path, s);
            } else if (value instanceof List<?> list) {
                var array = new com.google.gson.JsonArray();
                list.forEach(item -> array.add(String.valueOf(item)));
                root.add(spec.path, array);
            }
            spec.dirty = false;
        }
        try {
            if (this.file.getParent() != null) {
                Files.createDirectories(this.file.getParent());
            }
            Files.writeString(this.file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            com.tacz.guns.GunMod.LOGGER.error("Failed to write config {}", this.file, e);
        }
    }

    public List<String> getKeys() {
        return new ArrayList<>(this.values.keySet());
    }
}
