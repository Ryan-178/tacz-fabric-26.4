package com.tacz.guns.fabric.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 替代 Forge {@code DeferredRegister<T>} 的轻量实现。
 *
 * <p>用法和原来几乎一致：</p>
 * <pre>{@code
 * public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, GunMod.MOD_ID);
 * public static final RegistryEntry<Item> AMMO = ITEMS.register("ammo", AmmoItem::new);
 * // Mod 初始化时：
 * ModItems.ITEMS.register();
 * }</pre>
 *
 * <p>区别只在于：Forge 是在 RegisterEvent 里由框架回调注册，Fabric 需要显式调用 {@link #register()}，
 * 且必须在注册表冻结（frozen）之前完成，即 {@code onInitialize()} 期间。</p>
 */
public final class DeferredRegister<T> {
    private final Registry<T> registry;
    private final String namespace;
    private final List<Pending<T>> entries = new ArrayList<>();
    private boolean registered;

    private DeferredRegister(Registry<T> registry, String namespace) {
        this.registry = registry;
        this.namespace = namespace;
    }

    public static <T> DeferredRegister<T> create(Registry<T> registry, String namespace) {
        return new DeferredRegister<>(registry, namespace);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public <R extends T> RegistryEntry<R> register(String name, Supplier<R> supplier) {
        if (this.registered) {
            throw new IllegalStateException("DeferredRegister for " + this.namespace + " is already frozen");
        }
        Identifier id = Identifier.fromNamespaceAndPath(this.namespace, name);
        RegistryEntry<R> entry = new RegistryEntry<>(castRegistry(), id);
        this.entries.add(new Pending(id, supplier, entry));
        return entry;
    }

    /** 执行真正的注册，等价于 Forge 注册事件被触发的那一刻。 */
    public void register() {
        if (this.registered) {
            return;
        }
        for (Pending<T> pending : this.entries) {
            T value = pending.supplier.get();
            Registry.register(this.registry, pending.id, value);
            pending.entry.bind(value);
        }
        this.registered = true;
    }

    public Registry<T> getRegistry() {
        return this.registry;
    }

    public String getNamespace() {
        return this.namespace;
    }

    @SuppressWarnings("unchecked")
    private <R> Registry<R> castRegistry() {
        return (Registry<R>) (Registry<?>) this.registry;
    }

    private record Pending<R>(Identifier id, Supplier<R> supplier, RegistryEntry<R> entry) {
    }
}
