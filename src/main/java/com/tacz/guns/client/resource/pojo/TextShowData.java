package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tacz.guns.util.ColorHex;

/**
 * display json 的 {@code text_show} 条目：把一段文字画在模型某个骨骼的枢轴处。
 * 对齐上游 {@code com.tacz.guns.client.resource.pojo.display.gun.TextShow}。
 */
public final class TextShowData {
    private float scale = 1.0F;
    /** {@code left} / {@code center} / {@code right}。 */
    private String align = "center";
    private boolean shadow = false;
    private String colorText = "#FFFFFF";
    private int colorInt = 0xFFFFFF;
    private int light = 15;
    private String text = "";
    /** 文本里出现 {@code %rangefinder%} 时的最大测距距离；<0 回退 512。 */
    private int rangefinderMaxDistance = 512;
    private boolean hasRangefinder = false;

    private TextShowData() {
    }

    public static TextShowData parse(JsonObject json) {
        TextShowData data = new TextShowData();
        if (json == null) {
            return data;
        }
        if (json.has("scale") && json.get("scale").isJsonPrimitive()) {
            data.scale = json.get("scale").getAsFloat();
        }
        if (json.has("align") && json.get("align").isJsonPrimitive()) {
            data.align = json.get("align").getAsString();
        }
        if (json.has("shadow") && json.get("shadow").isJsonPrimitive()) {
            data.shadow = json.get("shadow").getAsBoolean();
        }
        if (json.has("color") && json.get("color").isJsonPrimitive()) {
            data.colorText = json.get("color").getAsString();
            try {
                data.colorInt = ColorHex.colorTextToRbgInt(data.colorText);
            } catch (RuntimeException ignored) {
                data.colorInt = 0xFFFFFF;
            }
        }
        if (json.has("light") && json.get("light").isJsonPrimitive()) {
            data.light = Math.max(0, Math.min(15, json.get("light").getAsInt()));
        }
        if (json.has("text") && json.get("text").isJsonPrimitive()) {
            data.text = json.get("text").getAsString();
        }
        JsonElement rangefinder = json.get("rangefinder");
        if (rangefinder != null && rangefinder.isJsonObject()) {
            data.hasRangefinder = true;
            JsonObject rf = rangefinder.getAsJsonObject();
            if (rf.has("max_distance") && rf.get("max_distance").isJsonPrimitive()) {
                int max = rf.get("max_distance").getAsInt();
                data.rangefinderMaxDistance = max < 0 ? 512 : max;
            }
        }
        return data;
    }

    public float getScale() {
        return scale;
    }

    public String getAlign() {
        return align;
    }

    public boolean isShadow() {
        return shadow;
    }

    public int getColorInt() {
        return colorInt;
    }

    public int getLight() {
        return light;
    }

    public String getText() {
        return text;
    }

    public boolean hasRangefinder() {
        return hasRangefinder;
    }

    public int getRangefinderMaxDistance() {
        return rangefinderMaxDistance;
    }
}
