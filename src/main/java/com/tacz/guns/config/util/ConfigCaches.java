package com.tacz.guns.config.util;

import com.tacz.guns.GunMod;

/**
 * 配置读取缓存初始化。必须等 ForgeConfigAPIPort 真正加载完配置之后再执行。
 *
 * <p>启动早期（构造入口）配置尚未加载；客户端标题界面时 SYNCED 配置也尚未从服务端下发。
 * 因此这里做成幂等、可重试：所有配置加载/重载事件、服务端启动、客户端 tick 都会调用
 * {@link #init()}，真正读取成功一次后直接返回；失败只提示一次，不刷屏。</p>
 */
public final class ConfigCaches {
    private static volatile boolean initialized = false;
    private static volatile boolean warned = false;

    private ConfigCaches() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        synchronized (ConfigCaches.class) {
            if (initialized) {
                return;
            }
            try {
                AmmoBlockConfigRead.init();
                HeadShotAABBConfigRead.init();
                InteractKeyConfigRead.init();
                GunPegboardItemConfigRead.init();
                initialized = true;
                warned = false;
                GunMod.LOGGER.info("配置缓存已初始化");
            } catch (RuntimeException e) {
                if (!warned) {
                    warned = true;
                    GunMod.LOGGER.info("配置缓存等待配置加载：{}", e.getMessage());
                }
            }
        }
    }

    /** 配置重载后强制重新读取。 */
    public static synchronized void reload() {
        initialized = false;
        init();
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
