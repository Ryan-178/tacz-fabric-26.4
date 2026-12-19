package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.index.CommonAmmoIndex;
import com.tacz.guns.resource.pojo.AmmoIndexPOJO;
import net.minecraft.resources.Identifier;

/**
 * 客户端弹药索引：服务端 {@link CommonAmmoIndex} 的客户端视图 + 显示数据。
 *
 * <p>名字与 tooltip 必须从索引里取；索引缺失就会掉回物品注册名的原始 key，
 * 屏幕上直接显示 {@code item.tacz.ammo} 这种未翻译英文——那就说明这条链路断了。</p>
 */
public class ClientAmmoIndex {
    private final Identifier id;
    private final CommonAmmoIndex common;
    private final GunDisplayInstance display = new GunDisplayInstance();

    public ClientAmmoIndex(Identifier id, CommonAmmoIndex common) {
        this.id = id;
        this.common = common;
    }

    public Identifier getId() {
        return id;
    }

    public CommonAmmoIndex getCommon() {
        return common;
    }

    private AmmoIndexPOJO pojo() {
        return common == null ? null : common.getPojo();
    }

    public String getName() {
        AmmoIndexPOJO pojo = pojo();
        return pojo == null || pojo.getName() == null ? "" : pojo.getName();
    }

    public String getTooltipKey() {
        AmmoIndexPOJO pojo = pojo();
        return pojo == null ? "" : pojo.getTooltip();
    }

    public int getStackSize() {
        return common == null ? 64 : common.getStackSize();
    }

    public int getSort() {
        return common == null ? 0 : common.getSort();
    }

    public GunDisplayInstance getDisplay() {
        return display;
    }
}
