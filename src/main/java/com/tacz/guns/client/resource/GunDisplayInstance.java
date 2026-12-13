package com.tacz.guns.client.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.client.resource.pojo.SoundData;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * 枪械显示实例：一把枪在客户端看到/听到/动起来所需的全部素材索引。
 *
 * <p>数据来自枪包 {@code assets/tacz/display/guns/<name>_display.json}。1.20.1 里这个类有 900 多行，
 * 大部分是瞄具、热成像、瞄具分划等细分渲染参数；这里保留真正被使用的那一组：
 * 模型、贴图、动画、槽位图、HUD 图、音效表、开镜倍率、枪口位置。</p>
 */
public class GunDisplayInstance {
    private final AnimationStateMachine<?> animationStateMachine = new AnimationStateMachine<>();

    private final Map<String, SoundData> sounds = new HashMap<>();
    private Identifier model;
    private Identifier texture;
    private Identifier animation;
    private Identifier slot;
    private Identifier hud;
    private Identifier hudEmpty;
    private float ironZoom = 1.0F;
    private float muzzleFlashSize = 1.0F;
    /** 显示文件本身，便于调试。 */
    private Identifier sourceFile;

    public GunDisplayInstance() {
    }

    /** 从 display 的 JSON 填充。调用方保证 JSON 是对象。 */
    public void readFrom(Identifier sourceFile, JsonObject json) {
        this.sourceFile = sourceFile;
        this.model = readId(json, "model");
        this.texture = readId(json, "texture");
        this.slot = readId(json, "slot");
        this.hud = readId(json, "hud");
        this.hudEmpty = readId(json, "hud_empty");
        this.ironZoom = json.has("iron_zoom") ? json.get("iron_zoom").getAsFloat() : 1.0F;
        this.muzzleFlashSize = json.has("muzzle_flash_size") ? json.get("muzzle_flash_size").getAsFloat() : 1.0F;
        // 动画文件：枪包的 animations 目录里按模型名命名，缺省与 model 同名。
        this.animation = readId(json, "animation");
        if (this.animation == null && this.model != null) {
            this.animation = this.model;
        }
        JsonElement soundsJson = json.get("sounds");
        if (soundsJson != null && soundsJson.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : soundsJson.getAsJsonObject().entrySet()) {
                try {
                    SoundData data = new SoundData.Deserializer().deserialize(entry.getValue(), SoundData.class, null);
                    this.sounds.put(entry.getKey(), data);
                } catch (RuntimeException ignored) {
                    // 单条音效写错不该让整把枪丢掉音效表。
                }
            }
        }
    }

    private static Identifier readId(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        return Identifier.tryParse(element.getAsString());
    }

    public AnimationStateMachine<?> getAnimationStateMachine() {
        return animationStateMachine;
    }

    public Map<String, SoundData> getSounds() {
        return sounds;
    }

    public SoundData getSound(String key) {
        return sounds.get(key);
    }

    public Identifier getModel() {
        return model;
    }

    public Identifier getTexture() {
        return texture;
    }

    public Identifier getAnimation() {
        return animation;
    }

    public Identifier getSlotTexture() {
        return slot;
    }

    public Identifier getHudTexture() {
        return hud;
    }

    public Identifier getHudEmptyTexture() {
        return hudEmpty == null ? hud : hudEmpty;
    }

    public float getIronZoom() {
        return ironZoom;
    }

    public float getMuzzleFlashSize() {
        return muzzleFlashSize;
    }

    public Identifier getSourceFile() {
        return sourceFile;
    }
}
