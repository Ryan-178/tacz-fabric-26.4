package com.tacz.guns.client.resource.index;

import com.tacz.guns.resource.index.CommonBlockIndex;
import com.tacz.guns.resource.pojo.BlockIndexPOJO;
import net.minecraft.resources.Identifier;

/** 客户端方块索引：名字来自枪包 index，显示数据来自 display/blocks。 */
public class ClientBlockIndex {
    private final Identifier id;
    private final CommonBlockIndex common;

    public ClientBlockIndex(Identifier id, CommonBlockIndex common) {
        this.id = id;
        this.common = common;
    }

    public Identifier getId() {
        return id;
    }

    public CommonBlockIndex getCommon() {
        return common;
    }

    public String getName() {
        BlockIndexPOJO pojo = common == null ? null : common.getPojo();
        return pojo == null || pojo.getName() == null ? "" : pojo.getName();
    }
}
