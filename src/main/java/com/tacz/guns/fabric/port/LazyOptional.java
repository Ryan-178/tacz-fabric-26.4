package com.tacz.guns.fabric.port;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Forge {@code net.minecraftforge.common.util.LazyOptional} 的最小替身。
 *
 * <p>Forge 里它承担两件事：惰性持有 Capability 实例、以及“能力可能随时失效（invalidate）”的通知。
 * 本工程的 Capability 已由 {@code entity/sync/core/DataHolderStore}（WeakHashMap）与各处直接持有的对象替代，
 * 所以这里只保留<b>取值语义</b>：{@code of(supplier)} / {@code empty()} / {@code orElse} /
 * {@code ifPresent} / {@code resolve} / {@code isPresent} / {@code invalidate}。</p>
 */
public final class LazyOptional<T> {
    private static final LazyOptional<?> EMPTY = new LazyOptional<>(null);
    private Supplier<T> supplier;
    private T value;

    private LazyOptional(Supplier<T> supplier) {
        this.supplier = supplier;
    }

    public static <T> LazyOptional<T> of(Supplier<T> supplier) {
        return new LazyOptional<>(Objects.requireNonNull(supplier));
    }

    @SuppressWarnings("unchecked")
    public static <T> LazyOptional<T> empty() {
        return (LazyOptional<T>) EMPTY;
    }

    public T orElse(T other) {
        T resolved = resolve().orElse(null);
        return resolved != null ? resolved : other;
    }

    public Optional<T> resolve() {
        if (this.supplier == null) {
            return Optional.ofNullable(this.value);
        }
        if (this.value == null) {
            this.value = this.supplier.get();
        }
        return Optional.ofNullable(this.value);
    }

    public void ifPresent(java.util.function.Consumer<? super T> consumer) {
        resolve().ifPresent(consumer);
    }

    public boolean isPresent() {
        return resolve().isPresent();
    }

    public void invalidate() {
        this.value = null;
        this.supplier = null;
    }

    public <R> LazyOptional<R> cast() {
        return (LazyOptional<R>) this;
    }

    /** 对应 Forge LazyOptional#map：为空时直接返回空。 */
    public <R> LazyOptional<R> map(java.util.function.Function<? super T, ? extends R> mapper) {
        T value = orElse(null);
        return value == null ? LazyOptional.empty() : LazyOptional.of(() -> mapper.apply(value));
    }
}
