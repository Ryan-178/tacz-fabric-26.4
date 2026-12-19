package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;

/**
 * display json 里的 {@code shell} 对象。
 *
 * <p>两种文件里都会出现这个键，内容互补：</p>
 * <ul>
 *   <li>枪械 display（{@code display/guns/*_display.json}）：抛壳的物理参数——
 *       {@code initial_velocity} / {@code random_velocity} / {@code acceleration} /
 *       {@code angular_velocity} / {@code living_time}（对应 1.20.1 的 {@code ShellEjection}）；</li>
 *   <li>弹药 display（{@code display/ammo/*_display.json}）：弹壳的 3D 模型与贴图
 *       （{@code model} / {@code texture}，对应 1.20.1 的 {@code ShellDisplay}）。</li>
 * </ul>
 *
 * <p>两端都做容错：缺字段用上游默认值，写错的向量直接忽略。</p>
 */
public final class ShellEjection {
    private final Identifier model;
    private final Identifier texture;
    private final float[] initialVelocity;
    private final float[] randomVelocity;
    private final float[] acceleration;
    private final float[] angularVelocity;
    private final float livingTime;
    /** 是否带抛壳物理参数（决定「这把枪开火要不要抛壳」）。 */
    private final boolean ejection;

    private ShellEjection(Identifier model, Identifier texture, float[] initialVelocity, float[] randomVelocity,
                          float[] acceleration, float[] angularVelocity, float livingTime, boolean ejection) {
        this.model = model;
        this.texture = texture;
        this.initialVelocity = initialVelocity;
        this.randomVelocity = randomVelocity;
        this.acceleration = acceleration;
        this.angularVelocity = angularVelocity;
        this.livingTime = livingTime;
        this.ejection = ejection;
    }

    /** 解析失败返回 null（不是对象 / 空对象）。 */
    public static ShellEjection parse(JsonObject json) {
        if (json == null) {
            return null;
        }
        Identifier model = readId(json, "model");
        Identifier texture = readId(json, "texture");
        boolean ejection = json.has("initial_velocity") || json.has("random_velocity")
                || json.has("acceleration") || json.has("angular_velocity") || json.has("living_time");
        if (!ejection && model == null && texture == null) {
            return null;
        }
        // 默认值取上游 ShellEjection 的字段初值。
        float[] initialVelocity = readVector(json, "initial_velocity", 8.0F, 5.0F, -0.5F);
        float[] randomVelocity = readVector(json, "random_velocity", 2.5F, 1.5F, 0.25F);
        float[] acceleration = readVector(json, "acceleration", 0.0F, -20.0F, 0.0F);
        float[] angularVelocity = readVector(json, "angular_velocity", -720.0F, -720.0F, 90.0F);
        float livingTime = 1.0F;
        if (json.has("living_time") && json.get("living_time").isJsonPrimitive()) {
            try {
                livingTime = Math.max(0.05F, json.get("living_time").getAsFloat());
            } catch (RuntimeException ignored) {
                livingTime = 1.0F;
            }
        }
        return new ShellEjection(model, texture, initialVelocity, randomVelocity,
                acceleration, angularVelocity, livingTime, ejection);
    }

    private static Identifier readId(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        return Identifier.tryParse(element.getAsString());
    }

    private static float[] readVector(JsonObject json, String key, float dx, float dy, float dz) {
        JsonElement element = json.get(key);
        if (element != null && element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.size() >= 3) {
                try {
                    return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
                } catch (RuntimeException ignored) {
                    // 写坏了就退回默认值。
                }
            }
        }
        return new float[]{dx, dy, dz};
    }

    public Identifier getModel() {
        return model;
    }

    public Identifier getTexture() {
        return texture;
    }

    public float[] getInitialVelocity() {
        return initialVelocity;
    }

    public float[] getRandomVelocity() {
        return randomVelocity;
    }

    public float[] getAcceleration() {
        return acceleration;
    }

    public float[] getAngularVelocity() {
        return angularVelocity;
    }

    public float getLivingTime() {
        return livingTime;
    }

    public boolean isEjection() {
        return ejection;
    }
}