package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;

/** <b>M5 占位类</b>：客户端索引（服务端不持有这些索引，见 MIGRATION.md 的客户端替身说明）。 */
public class ClientGunIndex {
    private final GunDisplayInstance defaultDisplay = new GunDisplayInstance();

    public String getName() {
        return "";
    }

    public String getTooltipKey() {
        return "";
    }

    public GunDisplayInstance getDefaultDisplay() {
        return defaultDisplay;
    }
}
