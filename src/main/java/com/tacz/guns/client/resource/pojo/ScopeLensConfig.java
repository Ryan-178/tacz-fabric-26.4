package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** 瞄具 display 中的 {@code scope_lens} 配置块。 */
public final class ScopeLensConfig {
    private static final ScopeLensConfig DEFAULT = new ScopeLensConfig();

    private final float distortion;
    private final float aberration;
    private final float edgeWidth;
    private final float vignetteStrength;
    private final float vignetteWidth;
    private final int tint;
    private final float tintStrength;
    private final String visionMode;

    private ScopeLensConfig() {
        this(0.05F, 0.007F, 0.35F, 1.0F, 0.35F, 0xFFD78780, 0.2F, "NORMAL");
    }

    private ScopeLensConfig(float distortion, float aberration, float edgeWidth, float vignetteStrength,
                            float vignetteWidth, int tint, float tintStrength, String visionMode) {
        this.distortion = distortion;
        this.aberration = aberration;
        this.edgeWidth = edgeWidth;
        this.vignetteStrength = vignetteStrength;
        this.vignetteWidth = vignetteWidth;
        this.tint = tint;
        this.tintStrength = tintStrength;
        this.visionMode = visionMode;
    }

    public static ScopeLensConfig getDefault() {
        return DEFAULT;
    }

    public static ScopeLensConfig parse(JsonObject json) {
        float distortion = readFloat(json, "distortion", 0.05F);
        float aberration = readFloat(json, "aberration", 0.007F);
        float edgeWidth = readFloat(json, "edge_width", 0.35F);
        float vignetteStrength = readFloat(json, "vignette_strength", 1.0F);
        float vignetteWidth = readFloat(json, "vignette_width", 0.35F);
        int tint = 0xFFD78780;
        if (json.has("tint") && json.get("tint").isJsonPrimitive()) {
            tint = LaserConfig.parseColor(json.get("tint").getAsString(), tint);
        }
        float tintStrength = readFloat(json, "tint_strength", 0.2F);
        String vision = "NORMAL";
        if (json.has("vision_mode") && json.get("vision_mode").isJsonPrimitive()) {
            vision = json.get("vision_mode").getAsString();
        }
        return new ScopeLensConfig(distortion, aberration, edgeWidth, vignetteStrength,
                vignetteWidth, tint, tintStrength, vision);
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

    public float getDistortion() {
        return distortion;
    }

    public float getAberration() {
        return aberration;
    }

    public float getEdgeWidth() {
        return edgeWidth;
    }

    public float getVignetteStrength() {
        return vignetteStrength;
    }

    public float getVignetteWidth() {
        return vignetteWidth;
    }

    public int getTint() {
        return tint;
    }

    public float getTintStrength() {
        return tintStrength;
    }

    public String getVisionMode() {
        return visionMode;
    }

    public boolean isThermal() {
        return "THERMAL".equalsIgnoreCase(visionMode) || "WHITE_HOT".equalsIgnoreCase(visionMode)
                || "BLACK_HOT".equalsIgnoreCase(visionMode);
    }
}
