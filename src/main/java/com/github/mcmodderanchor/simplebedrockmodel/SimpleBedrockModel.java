package com.github.mcmodderanchor.simplebedrockmodel;

import net.minecraft.resources.Identifier;

/**
 * 移植到 26.4 的 simplebedrockmodel（原 2.2.2-forge+mc1.20.1）。
 *
 * <p>Fabric 环境下不再有 Forge 的模组总线事件，模型与动画的注册改由
 * {@code com.tacz.guns.client.model.BedrockModelRegistry} 在客户端初始化时直接调用。</p>
 */
public final class SimpleBedrockModel {
    public static final String MOD_ID = "simplebedrockmodel";
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("simplebedrockmodel");

    private SimpleBedrockModel() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
