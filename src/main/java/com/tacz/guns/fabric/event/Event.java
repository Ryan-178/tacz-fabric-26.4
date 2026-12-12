package com.tacz.guns.fabric.event;

/**
 * 替代 Forge 的 {@code net.minecraftforge.eventbus.api.Event}。
 *
 * <p>Forge 的事件总线（{@code MinecraftForge.EVENT_BUS}）在 Fabric 上没有对应物，
 * 但 TACZ 对外暴露的 {@code api.event.common.*} 事件是**给附属模组监听的公开 API**，
 * 不能简单删掉。所以这里保留“事件对象 + 可取消 + 总线”三件套，用 {@link TaczEventBus} 自己分发。</p>
 */
public class Event {
    private boolean canceled;

    /** 对应 Forge 的 {@code @Cancelable} 标记：是否允许取消。 */
    public boolean isCancelable() {
        return false;
    }

    public boolean isCanceled() {
        return this.canceled;
    }

    public void setCanceled(boolean canceled) {
        if (!isCancelable()) {
            throw new UnsupportedOperationException(getClass().getName() + " is not cancelable");
        }
        this.canceled = canceled;
    }
}
