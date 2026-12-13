package com.tacz.guns.client.resource.pojo;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.lang.reflect.Type;

/**
 * 一条枪械音效声明。
 *
 * <p>枪包里可以写成字符串（{@code "tacz:ak47/ak47_shoot"}），也可以写成对象并带音量/音高，
 * 两者都支持。音量和音高还允许写成 {@code "0.9-1.1"} 这样的区间，取值时随机。</p>
 */
public final class SoundData {
    private final Identifier sound;
    private final float volumeMin;
    private final float volumeMax;
    private final float pitchMin;
    private final float pitchMax;

    public SoundData(Identifier sound, float volumeMin, float volumeMax, float pitchMin, float pitchMax) {
        this.sound = sound;
        this.volumeMin = volumeMin;
        this.volumeMax = volumeMax;
        this.pitchMin = pitchMin;
        this.pitchMax = pitchMax;
    }

    public static SoundData of(Identifier sound) {
        return new SoundData(sound, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    public Identifier getSound() {
        return sound;
    }

    public float resolveVolume(RandomSource random, float scale) {
        return sample(random, volumeMin, volumeMax) * scale;
    }

    public float resolvePitch(RandomSource random, float scale) {
        return sample(random, pitchMin, pitchMax) * scale;
    }

    private static float sample(RandomSource random, float min, float max) {
        if (max <= min) {
            return min;
        }
        return min + random.nextFloat() * (max - min);
    }

    private static float parseRange(JsonElement element, float fallback) {
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return element.getAsFloat();
        }
        String text = element.getAsString();
        int dash = text.indexOf('-');
        if (dash > 0) {
            try {
                float min = Float.parseFloat(text.substring(0, dash).trim());
                float max = Float.parseFloat(text.substring(dash + 1).trim());
                return (min + max) / 2.0F;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static final class Deserializer implements JsonDeserializer<SoundData> {
        @Override
        public SoundData deserialize(JsonElement json, Type type, JsonDeserializationContext context) throws JsonParseException {
            if (json.isJsonPrimitive()) {
                Identifier id = Identifier.tryParse(json.getAsString());
                if (id == null) {
                    throw new JsonParseException("invalid sound id: " + json);
                }
                return SoundData.of(id);
            }
            if (!json.isJsonObject()) {
                throw new JsonParseException("sound must be a string or an object");
            }
            JsonObject object = json.getAsJsonObject();
            String name = object.has("name") ? object.get("name").getAsString() : null;
            Identifier id = name == null ? null : Identifier.tryParse(name);
            if (id == null) {
                throw new JsonParseException("sound object missing name");
            }
            float volume = parseRange(object.get("volume"), 1.0F);
            float pitch = parseRange(object.get("pitch"), 1.0F);
            return new SoundData(id, volume, volume, pitch, pitch);
        }
    }
}
