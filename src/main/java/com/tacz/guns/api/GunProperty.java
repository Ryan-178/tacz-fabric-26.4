package com.tacz.guns.api;

import com.google.common.reflect.TypeToken;

public record GunProperty<T>(
        String name,
        Class<T> type
) {
    public static <T> GunProperty<T> of(String name, Class<T> type) {
        GunProperty<T> property = new GunProperty<>(name, type);
        GunProperties.ALL.put(name, property);
        return property;
    }

    @SuppressWarnings("unchecked")
    public static <T> GunProperty<T> of(String name, TypeToken<T> type) {
        GunProperty<T> property = new GunProperty<>(name, (Class<T>) type.getRawType());
        GunProperties.ALL.put(name, property);
        return property;
    }
}
