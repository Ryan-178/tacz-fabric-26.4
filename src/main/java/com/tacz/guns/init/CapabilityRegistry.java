package com.tacz.guns.init;

import com.tacz.guns.entity.sync.core.DataHolder;
public class CapabilityRegistry {
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.register(DataHolder.class);
    }
}
