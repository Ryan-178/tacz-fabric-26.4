package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** 配件/枪械 display 中的 {@code laser} 配置块。 */
public final class LaserConfig {
    private static final LaserConfig DEFAULT = new LaserConfig();

    private final int defaultColor;
    private final boolean canEdit;
    private final float length;
    private final float width;
    private final float thirdPersonLength;
    private final float thirdPersonWidth;

    private LaserConfig() {
        this(0xFFFF0000, true, 25.0F, 0.008F, 2.0F, 0.008F);
    }

    private LaserConfig(int defaultColor, boolean canEdit, float length, float width,
                        float thirdPersonLength, float thirdPersonWidth) {
        this.defaultColor = defaultColor;
        this.canEdit = canEdit;
        this.length = length;
        this.width = width;
        this.thirdPersonLength = thirdPersonLength;
        this.thirdPersonWidth = thirdPersonWidth;
    }

    public static LaserConfig getDefault() {
        return DEFAULT;
    }

    public static LaserConfig parse(JsonObject json) {
        int color = 0xFFFF0000;
        if (json.has("default_color") && json.get("default_color").isJsonPrimitive()) {
            color = parseColor(json.get("default_color").getAsString(), color);
        }
        boolean canEdit = readBool(json, "can_edit", true);
        float length = readFloat(json, "length", 25.0F);
        float width = readFloat(json, "width", 0.008F);
        float len3 = readFloat(json, "third_person_length", 2.0F);
        float width3 = readFloat(json, "third_person_width", 0.008F);
        return new LaserConfig(color, canEdit, length, width, len3, width3);
    }

    public static int parseColor(String raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        String s = raw.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        try {
            int rgb = (int) Long.parseLong(s, 16);
            return 0xFF000000 | (rgb & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean readBool(JsonObject json, String key, boolean def) {
        JsonElement e = json.get(key);
        if (e != null && e.isJsonPrimitive()) {
            try {
                return e.getAsBoolean();
            } catch (RuntimeException ignored) {
            }
        }
        return def;
    }

    private static float readFloat(JsonObject json, String key, float def) {
        JsonElement e = json.get(key);
        if (e != null && e.isJsonPrimitive()) {
            try {
                return e.getAsFloat();
            } catch (RuntimeException ignored) {
            }
        }
        return def;
    }

    public int getDefaultColor() {
        return defaultColor;
    }

    public boolean canEdit() {
        return canEdit;
    }

    public float getLength() {
        return length;
    }

    public float getWidth() {
        return width;
    }

    public float getThirdPersonLength() {
        return thirdPersonLength;
    }

    public float getThirdPersonWidth() {
        return thirdPersonWidth;
    }
}
