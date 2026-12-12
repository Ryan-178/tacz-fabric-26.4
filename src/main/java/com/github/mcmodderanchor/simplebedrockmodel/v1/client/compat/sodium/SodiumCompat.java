package com.github.mcmodderanchor.simplebedrockmodel.v1.client.compat.sodium;

/**
 * 26.4 兼容占位：上游通过 Sodium 的扩展顶点格式做批量渲染。
 * 26.4 的渲染走 {@code SubmitNodeCollector}，不再需要渲染器钩子，这里恒返回 false。
 */
public final class SodiumCompat {
    private SodiumCompat() {
    }

    public static void init() {
    }

    public static boolean isSodiumInstalled() {
        return false;
    }
}
