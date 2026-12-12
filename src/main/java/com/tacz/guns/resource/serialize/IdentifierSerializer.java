package com.tacz.guns.resource.serialize;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Type;

/**
 * {@link Identifier} 的 Gson 适配器。
 *
 * <p>1.20.1 里 {@code ResourceLocation} 能被 Gson 直接反序列化；26.4 的 {@code Identifier}
 * 改成了不可变值对象，普通的反射适配器会把它当结构体，遇到 JSON 里的字符串就抛
 * {@code Expected BEGIN_OBJECT but was STRING}。枪包里每个索引与数据文件都有若干个 id 字段，
 * 没有这个适配器，整包会一行都读不进来（实测 305 个文件全部失败）。</p>
 */
public final class IdentifierSerializer implements JsonSerializer<Identifier>, JsonDeserializer<Identifier> {
    @Override
    public JsonElement serialize(Identifier src, Type type, JsonSerializationContext context) {
        return new JsonPrimitive(src.toString());
    }

    @Override
    public Identifier deserialize(JsonElement json, Type type, JsonDeserializationContext context) throws JsonParseException {
        if (!json.isJsonPrimitive()) {
            throw new JsonParseException("expected a string id, got " + json);
        }
        Identifier parsed = Identifier.tryParse(json.getAsString());
        if (parsed == null) {
            throw new JsonParseException("invalid id: " + json.getAsString());
        }
        return parsed;
    }
}
