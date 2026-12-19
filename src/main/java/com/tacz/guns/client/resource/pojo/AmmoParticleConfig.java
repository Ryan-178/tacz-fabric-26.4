package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** 子弹拖尾粒子配置（display 的 {@code particle} 块）。 */
public final class AmmoParticleConfig {
    public final ParticleOptions options;
    public final float deltaX;
    public final float deltaY;
    public final float deltaZ;
    public final float speed;
    public final int lifeTime;
    public final int count;

    private AmmoParticleConfig(ParticleOptions options, float deltaX, float deltaY, float deltaZ,
                               float speed, int lifeTime, int count) {
        this.options = options;
        this.deltaX = deltaX;
        this.deltaY = deltaY;
        this.deltaZ = deltaZ;
        this.speed = speed;
        this.lifeTime = lifeTime;
        this.count = count;
    }

    public static AmmoParticleConfig parse(JsonObject json) {
        if (json == null || !json.has("name") || !json.get("name").isJsonPrimitive()) {
            return null;
        }
        Identifier id = Identifier.tryParse(json.get("name").getAsString());
        if (id == null) {
            return null;
        }
        ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.getValue(id);
        if (!(type instanceof SimpleParticleType simple)) {
            // 需要额外参数的复合粒子（block/item 等）没有通用参数可填，跳过。
            return null;
        }
        float dx = 0.0F;
        float dy = 0.0F;
        float dz = 0.0F;
        JsonElement delta = json.get("delta");
        if (delta != null && delta.isJsonArray()) {
            var arr = delta.getAsJsonArray();
            if (arr.size() >= 3) {
                try {
                    dx = arr.get(0).getAsFloat();
                    dy = arr.get(1).getAsFloat();
                    dz = arr.get(2).getAsFloat();
                } catch (RuntimeException ignored) {
                }
            }
        }
        float speed = readFloat(json, "speed", 0.0F);
        int life = Math.max(1, Math.round(readFloat(json, "life_time", 20.0F)));
        int count = Math.max(1, Math.round(readFloat(json, "count", 1.0F)));
        return new AmmoParticleConfig(simple, dx, dy, dz, speed, life, count);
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
}
