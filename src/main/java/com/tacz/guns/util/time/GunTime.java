package com.tacz.guns.util.time;

/**
 * 枪械玩法与动画共用的时间源。
 *
 * <p>1.20.1 里它转发给 {@code simplebedrockmodel} 的 {@code AnimationClock}
 * （一个能感知“单人游戏暂停”的时钟）。26.4 没有这个库，这里改用 {@link System#nanoTime()}。</p>
 *
 * <p><b>唯一的语义差别</b>：单人游戏暂停时系统时钟仍在走，所以暂停期间冷却会继续推进。
 * 对枪械的射击/换弹冷却来说这属于极小偏差，等 M5 移植 simplebedrockmodel 的动画时钟后再换回来。</p>
 */
public final class GunTime {
    /** 保留 -1 这个“从未发生”的哨兵值远离正常时间窗口。 */
    private static final long EPOCH_OFFSET_NANOS = 100_000L * 1_000_000L;
    private static volatile long originNanos = System.nanoTime();
    private static volatile long epoch;

    private GunTime() {
    }

    /** 当前纪元内的非负单调时间戳（纳秒）。 */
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

    /** 对应 {@code AnimationClock#shouldTick()}：系统时钟恒为 true（暂停不冻结）。 */
    public static boolean shouldTick() {
        return true;
    }

    /** 时间基准变化（例如离开世界）时递增；下发时间戳时用它判断客户端是否需要重设基准。 */
    public static long epoch() {
        nowNanos();
        return epoch;
    }

    public static synchronized void resetEpoch() {
        originNanos = System.nanoTime();
        epoch++;
    }

    /** 未设置或位于未来的时间戳一律视为超出窗口。 */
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
        long elapsed = nowMillis() - timestamp;
        return elapsed >= durationMillis;
    }
}
