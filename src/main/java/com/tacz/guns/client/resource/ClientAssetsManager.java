package com.tacz.guns.client.resource;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.tacz.guns.GunMod;
import com.tacz.guns.client.resource.pojo.PackInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;

/** 客户端资源（枪包元信息）总入口。 */
public final class ClientAssetsManager {
    public static final ClientAssetsManager INSTANCE = new ClientAssetsManager();
    private final Map<String, PackInfo> packInfos = new HashMap<>();

    private ClientAssetsManager() {
    }

    /** 资源重载后重新扫描各命名空间的 {@code assets/<ns>/gunpack_info.json}。 */
    public void reload(ResourceManager manager) {
        packInfos.clear();
        if (manager == null) {
            return;
        }
        for (String namespace : manager.getNamespaces()) {
            Identifier id = Identifier.fromNamespaceAndPath(namespace, "gunpack_info.json");
            manager.getResource(id).ifPresent(resource -> {
                try (BufferedReader reader = resource.openAsReader()) {
                    PackInfo info = GsonUtil.CLIENT_GSON.fromJson(reader, PackInfo.class);
                    if (info != null) {
                        packInfos.put(namespace, info);
                    }
                } catch (Exception e) {
                    GunMod.LOGGER.warn("无法解析枪包信息 {}", id, e);
                }
            });
        }
    }

    public PackInfo getPackInfo(Identifier id) {
        if (id == null) {
            return null;
        }
        return packInfos.get(id.getNamespace());
    }
}
