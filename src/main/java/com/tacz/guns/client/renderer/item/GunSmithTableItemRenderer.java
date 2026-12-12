package com.tacz.guns.client.renderer.item;

import com.tacz.guns.fabric.port.BlockEntityWithoutLevelRenderer;

/** M5 占位：物品渲染器，26.4 渲染管线接入后才能实现真正的绘制。 */
public class GunSmithTableItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final GunSmithTableItemRenderer INSTANCE = new GunSmithTableItemRenderer();

    public GunSmithTableItemRenderer() {
        super();
    }
}
