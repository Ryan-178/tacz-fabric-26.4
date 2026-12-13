package com.tacz.guns.client.resource;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.GsonUtil;
import com.google.gson.JsonObject;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.client.resource.index.ClientIndexManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.BufferedReader;
import java.util.Map;

/**
 * 加载枪包的显示数据（{@code assets/tacz/display/guns/*_display.json}）。
 *
 * <p>文件名约定是 {@code <枪名>_display.json}，枪 id 就是 {@code tacz:<枪名>}。
 * 显示数据决定了一把枪用哪个模型、哪张贴图、哪些音效，缺了它枪能开枪但没声音、没外形。</p>
 */
public final class ClientDisplayLoader {
    private static final String DIR = "display/guns";
    private static final String SUFFIX = "_display.json";

    private ClientDisplayLoader() {
    }

    /** 资源重载后调用：把显示数据挂到对应的客户端枪索引上。 */
    public static int loadAll() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getResourceManager() == null) {
            return 0;
        }
        int loaded = 0;
        Map<Identifier, Resource> files = minecraft.getResourceManager()
                .listResources(DIR, id -> id.getPath().endsWith(SUFFIX));
        for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
            Identifier fileId = entry.getKey();
            String path = fileId.getPath();
            String name = path.substring(DIR.length() + 1, path.length() - SUFFIX.length());
            Identifier gunId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), name);
            ClientGunIndex index = ClientIndexManager.getGun(gunId);
            if (index == null) {
                continue;
            }
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                JsonObject json = GsonUtil.CLIENT_GSON.fromJson(reader, JsonObject.class);
                if (json != null) {
                    index.getDefaultDisplay().readFrom(fileId, json);
                    loaded++;
                }
            } catch (Exception ignored) {
                // 单个显示文件坏了只影响这一把枪的外观/音效。
            }
        }
        return loaded;
    }
}
