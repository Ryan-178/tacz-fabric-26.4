package com.tacz.guns.fabric.event;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 替代 {@code MinecraftForge.EVENT_BUS}：只做 TACZ 自己那套事件的发布/订阅。
 *
 * <p>使用方式（附属模组）：</p>
 * <pre>{@code
 * TaczEventBus.addListener(GunFireEvent.class, event -> { ... });
 * }</pre>
 *
 * <p>语义与 Forge 对齐的部分：监听父类/接口上的事件也能收到子类事件；可取消事件一旦被取消，
 * 后续监听器不再收到（Forge 里是继续分发、由监听器自行判断，这里做了更严格的处理并在此注明）。</p>
 */
public final class TaczEventBus {
    private static final Map<Class<?>, CopyOnWriteArrayList<Consumer<?>>> LISTENERS = new ConcurrentHashMap<>();

    public static <T> void addListener(Class<T> eventType, Consumer<T> listener) {
        LISTENERS.computeIfAbsent(eventType, key -> new CopyOnWriteArrayList<>()).add(listener);
    }

    public static <T> void removeListener(Class<T> eventType, Consumer<T> listener) {
        List<Consumer<?>> list = LISTENERS.get(eventType);
        if (list != null) {
            list.remove(listener);
        }
    }

    /**
     * 对齐 Forge 的 {@code MinecraftForge.EVENT_BUS#post(Event)}：返回 {@code true} 表示事件<b>已被取消</b>
     * （不可取消的事件永远返回 {@code false}）。这样 1.20.1 里 {@code if (EVENT_BUS.post(event)) return;} 的写法
     * 可以原样搬过来。
     *
     * <p>之前这里把语义写反了（未取消返回 true），结果所有 {@code if (post(event))} 都当成了「被取消」：
     * 客户端每一次开火都会直接 FORGE_EVENT_CANCEL，枪根本打不响。此注释与实现已一起纠正。</p>
     */
    @SuppressWarnings("unchecked")
    public static <T extends Event> boolean post(T event) {
        for (Class<?> type : hierarchyOf(event.getClass())) {
            List<Consumer<?>> listeners = LISTENERS.get(type);
            if (listeners == null) {
                continue;
            }
            for (Consumer<?> listener : listeners) {
                ((Consumer<T>) listener).accept(event);
                if (event.isCancelable() && event.isCanceled()) {
                    return true;
                }
            }
        }
        return event.isCancelable() && event.isCanceled();
    }

    /** 事件类自身 + 所有父类 + 所有接口（与 Forge 的层级分发保持一致）。 */
    private static Set<Class<?>> hierarchyOf(Class<?> type) {
        Set<Class<?>> result = new LinkedHashSet<>();
        List<Class<?>> queue = new ArrayList<>();
        queue.add(type);
        while (!queue.isEmpty()) {
            Class<?> current = queue.remove(0);
            if (current == null || current == Object.class || !result.add(current)) {
                continue;
            }
            Class<?> superclass = current.getSuperclass();
            if (superclass != null) {
                queue.add(superclass);
            }
            for (Class<?> anInterface : current.getInterfaces()) {
                queue.add(anInterface);
            }
        }
        return result;
    }

    private TaczEventBus() {
    }
}
