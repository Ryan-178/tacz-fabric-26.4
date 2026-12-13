package com.github.mcmodderanchor.simplebedrockmodel.v1.resource;

/**
 * 上游这里是把两个资源集注册成 Forge 的 reload listener。26.4 / Fabric 上<b>刻意不这么做</b>：
 *
 * <p>一旦注册进 Fabric 的 {@code ResourceManagerHelper}，它就是 {@code Minecraft.<init>} 里
 * {@code createReload(...)} 的一环，任何异常都会让整个资源重载失败——原版的字体、音效、
 * GUI 纹理全部不 apply，客户端表现为「菜单是空的、完全没有声音、什么都点不动」。
 * 一个内容模组不该有这种能力。</p>
 *
 * <p>所以索引改由 {@code TaczClient} 在资源管理器就绪后的第一个 tick 里手动 {@code bind}，
 * 见 {@link BedrockModelResourceSet#bind} 与 {@link BedrockAnimationResourceSet#bind}。
 * 这里保留空方法只是为了不打断调用方。</p>
 */
public final class ReloadListenersRegister {
    private ReloadListenersRegister() {
    }

    public static void registerClient() {
        // 故意留空，见类注释。
    }

    public static void registerServer() {
        // 服务端不做渲染，模型与动画只在客户端使用。
    }
}
