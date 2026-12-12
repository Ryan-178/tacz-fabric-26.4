package com.tacz.guns.fabric.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Fabric 侧的注册对象，对应 Forge 的 {@code RegistryObject<T>}。
 *
 * <p>Forge 的 RegistryObject 由 DeferredRegister 在注册事件里填充；Fabric 没有统一的注册事件，
 * 注册在 {@code onInitialize()} 中直接写入 {@link Registry}。因此这里保存“注册键”，
 * {@link #get()} 直接读取注册表，语义与 RegistryObject 一致。</p>
 */
public final class RegistryEntry<T> implements Supplier<T> {
    private final Registry<T> registry;
    private final Identifier id;
    @Nullable
    private T value;

    RegistryEntry(Registry<T> registry, Identifier id) {
        this.registry = registry;
        this.id = id;
    }

    void bind(T value) {
        this.value = value;
    }

    public Identifier getId() {
        return this.id;
    }

    @Override
    public T get() {
        if (this.value == null) {
            // 允许“先声明、注册后再取”的写法，与 Forge 的 RegistryObject 行为保持一致
            this.value = this.registry.getValue(this.id);
        }
        if (this.value == null) {
            throw new IllegalStateException("Registry entry " + this.id + " is not registered yet");
        }
        return this.value;
    }

    public boolean isPresent() {
        return this.value != null || this.registry.getValue(this.id) != null;
    }

    public Identifier getKey() {
        return this.id;
    }

    @Override
    public String toString() {
        return "RegistryEntry[" + this.id + "]";
    }
}
