package com.tacz.guns.client.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.client.resource.pojo.AmmoParticleConfig;
import com.tacz.guns.client.resource.pojo.LaserConfig;
import com.tacz.guns.client.resource.pojo.ScopeLensConfig;
import com.tacz.guns.client.resource.pojo.ShellEjection;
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
    /** display 的 {@code text_show}：骨骼名 → 文字显示配置。 */
    private final Map<String, com.tacz.guns.client.resource.pojo.TextShowData> textShows = new HashMap<>();
    private Identifier model;
    private Identifier texture;
    private Identifier animation;
    /** display 的 {@code use_default_animation}：{@code rifle} / {@code pistol}，枪自带动画缺失时用内置默认动画补齐。 */
    private String defaultAnimationType;
    private Identifier slot;
    private Identifier hud;
    private Identifier hudEmpty;
    private float ironZoom = 1.0F;
    /** 第一人称持枪模型的投影 FOV（display 的 {@code model_fov}，默认 70）。 */
    private float modelFov = 70.0F;
    /** 开镜时持枪模型的投影 FOV（display 的 {@code zoom_model_fov}，默认 70）。 */
    private float zoomModelFov = 70.0F;
    /** 枪口火焰贴图（display 的 {@code muzzle_flash.texture}），没有就表示这把枪不画火光。 */
    private Identifier muzzleFlashTexture;
    /** 枪口火焰缩放（display 的 {@code muzzle_flash.scale}）。 */
    private float muzzleFlashScale = 1.0F;
    private float[] zoom;
    /** 开镜后是否仍强制显示准星（display 的 {@code show_crosshair}，默认 false＝开镜隐藏准星）。 */
    private boolean showCrosshair = false;
    /** 抛壳物理参数（display 的 {@code shell} 且带速度字段时非空）。 */
    private ShellEjection shellEjection;
    /** 枪械 display 自带的弹壳模型 / 贴图（通常为空，走弹药 display 的 shell）。 */
    private Identifier shellModel;
    private Identifier shellTexture;
    /** 显示文件本身，便于调试。 */
    private Identifier sourceFile;
    /** 激光配置（display 的 {@code laser} 块），没有表示该物品不带激光。 */
    private LaserConfig laserConfig;
    /** 是否为瞄具（display 的 {@code scope}），命中后显示瞄镜遮罩。 */
    private boolean scope = false;
    /** 瞄具镜片配置（display 的 {@code scope_lens}）。 */
    private ScopeLensConfig scopeLens = ScopeLensConfig.getDefault();
    /** 子弹拖尾粒子（display 的 {@code particle} 块）。 */
    private AmmoParticleConfig particle;
    /** 第三人称持枪姿态名（display 的 {@code third_person_animation}，缺省 {@code default}）。 */
    private String thirdPersonAnimation = "default";
    /** 第三人称持枪模型缩放（display 的 {@code transform.scale.thirdperson}，默认 0.6）。 */
    private final org.joml.Vector3f thirdPersonScale = new org.joml.Vector3f(0.6F, 0.6F, 0.6F);

    public GunDisplayInstance() {
    }

    /** 从 display 的 JSON 填充。调用方保证 JSON 是对象。 */
    public void readFrom(Identifier sourceFile, JsonObject json) {
        this.sourceFile = sourceFile;
        JsonElement laserJson = json.get("laser");
        if (laserJson != null && laserJson.isJsonObject()) {
            this.laserConfig = LaserConfig.parse(laserJson.getAsJsonObject());
        }
        if (json.has("scope") && json.get("scope").isJsonPrimitive()) {
            try {
                this.scope = json.get("scope").getAsBoolean();
            } catch (RuntimeException ignored) {
                this.scope = false;
            }
        }
        JsonElement textShowJson = json.get("text_show");
        if (textShowJson != null && textShowJson.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : textShowJson.getAsJsonObject().entrySet()) {
                if (entry.getValue() != null && entry.getValue().isJsonObject()) {
                    this.textShows.put(entry.getKey(),
                            com.tacz.guns.client.resource.pojo.TextShowData.parse(entry.getValue().getAsJsonObject()));
                }
            }
        }
        JsonElement particleJson = json.get("particle");
        if (particleJson != null && particleJson.isJsonObject()) {
            this.particle = AmmoParticleConfig.parse(particleJson.getAsJsonObject());
        }
        JsonElement lensJson = json.get("scope_lens");
        if (lensJson != null && lensJson.isJsonObject()) {
            this.scopeLens = ScopeLensConfig.parse(lensJson.getAsJsonObject());
        }
        this.model = readId(json, "model");
        this.texture = readId(json, "texture");
        this.slot = readId(json, "slot");
        this.hud = readId(json, "hud");
        this.hudEmpty = readId(json, "hud_empty");
        this.ironZoom = json.has("iron_zoom") ? json.get("iron_zoom").getAsFloat() : 1.0F;
        this.modelFov = readFloat(json, "model_fov", 70.0F);
        this.zoomModelFov = readFloat(json, "zoom_model_fov", 70.0F);
        JsonElement muzzleFlash = json.get("muzzle_flash");
        if (muzzleFlash != null && muzzleFlash.isJsonObject()) {
            JsonObject mf = muzzleFlash.getAsJsonObject();
            this.muzzleFlashTexture = readId(mf, "texture");
            if (mf.has("scale") && mf.get("scale").isJsonPrimitive()) {
                this.muzzleFlashScale = mf.get("scale").getAsFloat();
            }
        }
        if (json.has("show_crosshair") && json.get("show_crosshair").isJsonPrimitive()) {
            try {
                this.showCrosshair = json.get("show_crosshair").getAsBoolean();
            } catch (RuntimeException ignored) {
                this.showCrosshair = false;
            }
        }
        JsonElement shellJson = json.get("shell");
        if (shellJson != null && shellJson.isJsonObject()) {
            ShellEjection parsed = ShellEjection.parse(shellJson.getAsJsonObject());
            if (parsed != null) {
                if (parsed.isEjection()) {
                    this.shellEjection = parsed;
                }
                if (parsed.getModel() != null) {
                    this.shellModel = parsed.getModel();
                }
                if (parsed.getTexture() != null) {
                    this.shellTexture = parsed.getTexture();
                }
            }
        }
        if (json.has("zoom") && json.get("zoom").isJsonArray()) {
            com.google.gson.JsonArray arr = json.getAsJsonArray("zoom");
            this.zoom = new float[arr.size()];
            for (int i = 0; i < arr.size(); i++) {
                this.zoom[i] = arr.get(i).getAsFloat();
            }
        }
        // 动画文件：枪包的 animations 目录里按模型名命名，缺省与 model 同名。
        this.animation = readId(json, "animation");
        JsonElement defaultAnim = json.get("use_default_animation");
        if (defaultAnim != null && defaultAnim.isJsonPrimitive()) {
            this.defaultAnimationType = defaultAnim.getAsString();
        }
        if (this.animation == null && this.model != null) {
            this.animation = this.model;
        }
        JsonElement thirdPerson = json.get("third_person_animation");
        if (thirdPerson != null && thirdPerson.isJsonPrimitive()) {
            String name = thirdPerson.getAsString();
            if (name != null && !name.isEmpty()) {
                this.thirdPersonAnimation = name;
            }
        }
        // transform.scale.thirdperson：上游默认 0.6，缺省时保持同一个默认值，
        // 保证没写 transform 的枪包在第三人称里也不会大得像火箭筒。
        JsonElement transformJson = json.get("transform");
        if (transformJson != null && transformJson.isJsonObject()) {
            JsonElement scaleJson = transformJson.getAsJsonObject().get("scale");
            if (scaleJson != null && scaleJson.isJsonObject()) {
                JsonElement tpScale = scaleJson.getAsJsonObject().get("thirdperson");
                if (tpScale != null && tpScale.isJsonArray()) {
                    com.google.gson.JsonArray arr = tpScale.getAsJsonArray();
                    if (arr.size() >= 3) {
                        try {
                            this.thirdPersonScale.set(arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat());
                        } catch (RuntimeException ignored) {
                            // 数值写坏时沿用默认 0.6。
                        }
                    }
                }
            }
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

    /** 第三人称持枪姿态名，默认 {@code default}。 */
    public String getThirdPersonAnimation() {
        return thirdPersonAnimation;
    }

    /** 第三人称持枪模型缩放（display 的 {@code transform.scale.thirdperson}，默认 0.6）。 */
    public org.joml.Vector3f getThirdPersonScale() {
        return thirdPersonScale;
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

    /** 瞄具倍率（display 的 {@code zoom} 数组），没有就返回 null。 */
    public float[] getZoom() {
        return zoom;
    }

    public Identifier getTexture() {
        return texture;
    }

    public Identifier getAnimation() {
        return animation;
    }

    /** display 的 {@code use_default_animation} 类型（{@code rifle}/{@code pistol}），没有时为 null。 */
    public String getDefaultAnimationType() {
        return defaultAnimationType;
    }

    /** display 的 {@code text_show}：骨骼名 → 文字显示配置。 */
    public Map<String, com.tacz.guns.client.resource.pojo.TextShowData> getTextShows() {
        return textShows;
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

    public Identifier getMuzzleFlashTexture() {
        return muzzleFlashTexture;
    }

    public float getMuzzleFlashScale() {
        return muzzleFlashScale;
    }

    public boolean isShowCrosshair() {
        return showCrosshair;
    }

    public ShellEjection getShellEjection() {
        return shellEjection;
    }

    public Identifier getShellModel() {
        return shellModel;
    }

    public Identifier getShellTexture() {
        return shellTexture;
    }

    public Identifier getSourceFile() {
        return sourceFile;
    }

    public LaserConfig getLaserConfig() {
        return laserConfig;
    }

    public boolean isScope() {
        return scope;
    }

    public ScopeLensConfig getScopeLens() {
        return scopeLens;
    }

    public AmmoParticleConfig getParticle() {
        return particle;
    }

    public float getModelFov() {
        return modelFov;
    }

    public float getZoomModelFov() {
        return zoomModelFov;
    }

    private static float readFloat(JsonObject json, String key, float fallback) {
        JsonElement element = json.get(key);
        if (element != null && element.isJsonPrimitive()) {
            try {
                return element.getAsFloat();
            } catch (RuntimeException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
