package com.tacz.guns.fabric.config;

import com.tacz.guns.GunMod;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/**
 * 配置注册：直接交给前置 <b>ForgeConfigAPIPort 26.4.1</b>，不再自己写 TOML/JSON 解析。
 *
 * <p>26.x 的前置给的是 <b>NeoForge 版</b>的 {@link ModConfigSpec}（`net.neoforged.neoforge.common`），
 * 与 1.20.1 的 `net.minecraftforge.common.ForgeConfigSpec` API 同形，只是包名和类型枚举不同。
 * 因此 14 个配置类的改动只有 import 一行。</p>
 *
 * <p>类型映射（Forge → NeoForge/前置）：</p>
 * <ul>
 *   <li>COMMON → {@code STARTUP}：启动早期加载、不参与热重载，语义与 Forge 的 COMMON 一致</li>
 *   <li>SERVER → {@code SYNCED}：服务端权威、会同步下发给客户端（TACZ 的 SyncConfig 正是这个用途）</li>
 *   <li>CLIENT → {@code CLIENT}</li>
 * </ul>
 */
public final class ModConfigRegistry {
    public enum Type {
        COMMON(ModConfig.Type.STARTUP),
        SERVER(ModConfig.Type.SYNCED),
        CLIENT(ModConfig.Type.CLIENT);

        private final ModConfig.Type neoType;

        Type(ModConfig.Type neoType) {
            this.neoType = neoType;
        }
    }

    private static final Map<Type, ModConfigSpec> SPECS = new EnumMap<>(Type.class);

    public static void register(Type type, ModConfigSpec spec) {
        // 落盘、读取、默认值生成、热重载全部由前置负责
        ConfigRegistry.INSTANCE.register(GunMod.MOD_ID, type.neoType, spec);
        SPECS.put(type, spec);
    }

    /** 前置自己会在卸载/重载时保存，这里保留入口只为兼容老的调用点。 */
    public static void saveAll() {
        SPECS.values().forEach(spec -> {
            if (spec.isLoaded()) {
                spec.save();
            }
        });
    }

    public static boolean isRegistered(Type type) {
        return SPECS.containsKey(type);
    }

    private ModConfigRegistry() {
    }
}
