package com.tacz.guns.fabric.port.forge;

public interface Cancelable {
    void setCanceled(boolean canceled);

    boolean isCanceled();
}
