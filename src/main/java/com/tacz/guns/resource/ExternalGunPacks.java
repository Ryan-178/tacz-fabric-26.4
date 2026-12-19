package com.tacz.guns.resource;

import com.tacz.guns.GunMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 外部枪包加载：扫描 {@code config/tacz/custom/} 下的文件夹与 zip，把每个枪包当作
 * 一个必选资源包注入 {@code PackRepository}，这样客户端贴图/模型/音效与服务端数据
 * 会跟内置资源包走同一条资源加载与重载链路。
 */
public final class ExternalGunPacks {
    private ExternalGunPacks() {
    }

    public static Path customDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("tacz").resolve("custom");
    }

    /** 在 PackRepository 发现可用资源包后追加外部枪包。 */
    public static void appendPacks(Map<String, Pack> available) {
        Path dir = customDir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> children = Files.list(dir)) {
            List<Path> entries = children.sorted().toList();
            for (Path entry : entries) {
                Pack pack = createPack(entry);
                if (pack != null) {
                    available.put(pack.getId(), pack);
                }
            }
        } catch (IOException e) {
            GunMod.LOGGER.warn("无法扫描外部枪包目录 {}", dir, e);
        }
    }

    public static Map<String, Path> listPacks() {
        Map<String, Path> result = new LinkedHashMap<>();
        Path dir = customDir();
        if (!Files.isDirectory(dir)) {
            return result;
        }
        try (Stream<Path> children = Files.list(dir)) {
            children.sorted().forEach(entry -> {
                String name = entry.getFileName().toString();
                if (Files.isDirectory(entry)) {
                    if (Files.isDirectory(entry.resolve("assets")) || Files.isDirectory(entry.resolve("data"))) {
                        result.put(name, entry);
                    }
                } else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    result.put(name, entry);
                }
            });
        } catch (IOException ignored) {
        }
        return result;
    }

    private static Pack createPack(Path path) {
        try {
            boolean zip = Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip");
            boolean folder = Files.isDirectory(path)
                    && (Files.isDirectory(path.resolve("assets")) || Files.isDirectory(path.resolve("data")));
            if (!zip && !folder) {
                return null;
            }
            String rawName = path.getFileName().toString();
            String title = rawName.endsWith(".zip") ? rawName.substring(0, rawName.length() - 4) : rawName;
            String id = "tacz_custom_" + rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
            PackLocationInfo location = new PackLocationInfo(id,
                    Component.literal("TACZ Gun Pack: " + title), PackSource.BUILT_IN, Optional.empty());
            Pack.ResourcesSupplier supplier = zip
                    ? new FilePackResources.FileResourcesSupplier(path)
                    : new PathPackResources.PathResourcesSupplier(path);
            Pack.Metadata metadata = new Pack.Metadata(
                    Component.literal("TACZ custom gun pack " + title),
                    PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
            PackSelectionConfig selection = new PackSelectionConfig(true, Pack.Position.TOP, true);
            Pack pack = new Pack(location, supplier, metadata, selection);
            GunMod.LOGGER.info("已发现外部枪包 {} ({})", title, path);
            return pack;
        } catch (RuntimeException e) {
            GunMod.LOGGER.warn("外部枪包 {} 解析失败", path, e);
            return null;
        }
    }
}
