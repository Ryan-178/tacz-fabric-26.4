package com.tacz.guns.api.event.common;

/**
 * <b>兼容层占位接口</b>：原版用它把 TACZ 事件转发给 KubeJS。
 *
 * <p>KubeJS 的 Fabric 版（KubeJS 7+）事件注册 API 与 Forge 版差别很大，属于 M7 兼容层范围。
 * 这里保留空接口，让 {@code AttachmentPropertyEvent} / {@code AmmoHitBlockEvent} 等事件类原样编译；
 * {@code postEvent()} 全部变成无操作。</p>
 */
public interface KubeJSGunEventPoster<T> {
    default void postEvent(T event) {
        // M7: 接入 KubeJS Fabric 版的事件脚本绑定
    }
}
