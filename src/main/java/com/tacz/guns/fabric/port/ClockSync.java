package com.tacz.guns.fabric.port;

/**
 * 客户端/服务端基准时钟的落点。
 *
 * <p>1.20.1 里这两个时间戳是直接写进 {@code ShooterDataHolder} / {@code LocalPlayerDataHolder}
 * 的字段（属于玩法数据）。这两个 holder 在 341 文件闭包里，所以先放到这里，
 * 等 holder 移植完成后改成写 holder 即可，消息与同步逻辑不用动。</p>
 */
public final class ClockSync {
    private static volatile long serverBaseTimestamp = -1L;
    private static volatile long clientBaseTimestamp = -1L;

    /** 服务端记录的“收到客户端回包”的时间戳。 */
    public static long getServerBaseTimestamp() {
        return serverBaseTimestamp;
    }

    public static void setServerBaseTimestamp(long timestamp) {
        serverBaseTimestamp = timestamp;
    }

    /** 客户端记录的“收到服务端同步包”的时间戳。 */
    public static long getClientBaseTimestamp() {
        return clientBaseTimestamp;
    }

    public static void setClientBaseTimestamp(long timestamp) {
        clientBaseTimestamp = timestamp;
    }

    private ClockSync() {
    }
}
