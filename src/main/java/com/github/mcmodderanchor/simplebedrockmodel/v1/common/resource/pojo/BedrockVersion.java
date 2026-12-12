package com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo;

/**
 * 26.4 移植：上游用 Apache Maven 的 {@code VersionRange} 解析 {@code [1.10.0]} / {@code [1.12.0,)} 这类区间，
 * 这里只保留判断「旧版 / 新版」所必需的最小逻辑，避免为了两行比较引入 Maven 依赖。
 */
public enum BedrockVersion {
    /** 旧版本：仅 1.10.0 */
    LEGACY,
    /** 新版本：1.12.0 及以上（1.14.0 / 1.16.0 / 1.21.0 都走这条） */
    NEW;

    public static boolean isNewVersion(BedrockModelPOJO bedrockModel) {
        int[] version = parse(bedrockModel.getFormatVersion());
        return compare(version, new int[]{1, 12, 0}) >= 0;
    }

    public static boolean isLegacyVersion(BedrockModelPOJO bedrockModel) {
        return !isNewVersion(bedrockModel);
    }

    private static int[] parse(String version) {
        if (version == null || version.isBlank()) {
            return new int[]{0, 0, 0};
        }
        String[] parts = version.trim().split("\\.");
        int[] result = new int[]{0, 0, 0};
        for (int i = 0; i < Math.min(parts.length, 3); i++) {
            try {
                result[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }

    private static int compare(int[] a, int[] b) {
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return Integer.compare(a[i], b[i]);
            }
        }
        return 0;
    }
}
