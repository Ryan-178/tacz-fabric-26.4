package com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.serialize;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.SoundEffectKeyframes;
import com.google.gson.*;
import it.unimi.dsi.fastutil.doubles.Double2ObjectRBTreeMap;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;

import java.lang.reflect.Type;
import java.util.Map;

@SuppressWarnings("ALL")
public class SoundEffectKeyframesSerializer implements JsonDeserializer<SoundEffectKeyframes> {
    @Override
    public SoundEffectKeyframes deserialize(JsonElement json, Type type, JsonDeserializationContext context) throws JsonParseException {
        Double2ObjectRBTreeMap<Identifier> keyframes = new Double2ObjectRBTreeMap<>();
        // 如果是对象
        if (json.isJsonObject()) {
            JsonObject jsonObject = json.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entrySet : jsonObject.entrySet()) {
                double time = Double.parseDouble(entrySet.getKey());
                JsonElement value = entrySet.getValue();
                if (value.isJsonObject()) {
                    String soundId = GsonHelper.getAsString(value.getAsJsonObject(), "effect");
                    // 枪包里有几处音效 id 不是合法资源路径（例如 tacz:ak74m:xxx、反斜杠分隔），
                    // 1.20.1 的 ResourceLocation 只打 warn，26.4 的 Identifier 会直接抛异常，
                    // 连带整把枪的动画都加载失败。这里跳过该音效，动作本身照常保留。
                    // 有一部分音效只写了名字（ar_akilo_drop），没写命名空间。
                    // 26.4 的 tryParse 会给它补 minecraft 前缀，指向一个不存在的文件；
                    // 枪包音效全都属于 tacz，这里直接按 tacz 补全。
                    Identifier id = soundId.indexOf(':') < 0
                            ? Identifier.fromNamespaceAndPath("tacz", soundId)
                            : Identifier.tryParse(soundId);
                    if (id != null) {
                        keyframes.put(time, id);
                    }
                }
            }
            return new SoundEffectKeyframes(keyframes);
        }
        return new SoundEffectKeyframes(keyframes);
    }
}
