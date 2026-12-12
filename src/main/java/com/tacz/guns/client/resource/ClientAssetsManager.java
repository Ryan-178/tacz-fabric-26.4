package com.tacz.guns.client.resource;

import com.tacz.guns.client.resource.pojo.PackInfo;
import net.minecraft.resources.Identifier;

/**
 * <b>M5 占位类</b>：客户端资源（模型/贴图/音效）的总入口。
 *
 * <p>服务端只用到 {@link #getPackInfo(Identifier)}（给物品 tooltip 显示枪包名），
 * 这里返回 null 即可，调用方本来就有 null 分支。</p>
 */
public final class ClientAssetsManager {
    public static final ClientAssetsManager INSTANCE = new ClientAssetsManager();

    private ClientAssetsManager() {
    }

    public PackInfo getPackInfo(Identifier id) {
        return null;
    }
}
