package com.tacz.guns.util.time;

import net.fabricmc.loader.api.FabricLoader;

/**
 * 枪械玩法与动画的时间源。
 *
 * <p><b>迁移说明：</b>1.20.1 版本基于 {@code simplebedrockmodel} 的 {@code AnimationClock}
 * （单人游戏暂停时时钟跟着停，专用服务端上不停）。这个库还没有 26.4 版本，所以这里先用
 * {@link System#nanoTime()} 顶替，语义差别只有一条：<b>单人游戏按 ESC 暂停时，时钟仍在走</b>。
 * M5 移植骨骼模型后，把 {@code CLOCK} 换回 {@code AnimationClocks.client()} 即可，
 * 其余方法（epoch、isWithin、hasElapsed）都不受影响。</p>
 */
public final class GunTime {
    private static final long EPOCH_OFFSET_NANOS = 100_000L * 1_000_000L;

    private static volatile long originNanos = System.nanoTime();
    private static volatile long epoch;

    private GunTime() {
    }

    /** 当前时钟纪元内的、非负的单调时间戳（纳秒）。 */
    public static long nowNanos() {
        long raw = System.nanoTime();
        long origin = originNanos;
        if (raw < origin) {
            synchronized (GunTime.class) {
                if (raw < originNanos) {
                    originNanos = raw;
                    epoch++;
                }
                origin = originNanos;
            }
        }
        return EPOCH_OFFSET_NANOS + Math.max(0L, raw - origin);
    }

    public static long nowMillis() {
        return nowNanos() / 1_000_000L;
    }

    /**
     * 是否应该推进动画。原实现在单人游戏暂停时返回 false；
     * 这里退化为“游戏逻辑在跑就推进”，见类注释。
     */
    public static boolean shouldTick() {
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            return true;
        }
        return !Thread.currentThread().getName().contains("Render");
    }

    /** 客户端离开世界、动画时钟重置时变化。 */
    public static long epoch() {
        nowNanos();
        return epoch;
    }

    public static synchronized void resetEpoch() {
        originNanos = System.nanoTime();
        epoch++;
    }

    /** 未设置或位于未来的时间戳不在窗口内。 */
    public static boolean isWithin(long timestamp, long durationMillis) {
        if (timestamp < 0 || durationMillis <= 0) {
            return false;
        }
        long elapsed = nowMillis() - timestamp;
        return elapsed >= 0 && elapsed < durationMillis;
    }

    public static boolean hasElapsed(long timestamp, long durationMillis) {
        if (timestamp < 0) {
            return false;
        }
        return nowMillis() - timestamp >= durationMillis;
    }
}
