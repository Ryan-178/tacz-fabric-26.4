package com.tacz.guns.fabric.port;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * 网络层与玩法层之间的接缝（seam）。
 *
 * <p>1.20.1 的消息处理体是直接写 {@code IGunOperator.fromLivingEntity(player).xxx(...)}。
 * {@code IGunOperator} / {@code GunOperator} 属于玩法核心（枪包数据、弹药、状态机、动画），
 * 不在“框架层迁移”的范围内。这里的每个方法都与 {@code IGunOperator} 上的同名方法一一对应，
 * 参数也保持一致，因此玩法层落地后只需要：</p>
 *
 * <pre>{@code
 * GunOperatorHooks.setDelegate(new GunOperatorHooks.Delegate() {
 *     public void aim(ServerPlayer p, boolean aim) { IGunOperator.fromLivingEntity(p).aim(aim); }
 *     ...
 * });
 * }</pre>
 *
 * <p>默认实现只打 debug 日志，不会改变玩家状态（等于“能通信但不生效”）。</p>
 */
public final class GunOperatorHooks {
    private static final Logger LOGGER = LoggerFactory.getLogger("TACZ/Port");

    public interface Delegate {
        void aim(ServerPlayer player, boolean aim);

        void zoom(ServerPlayer player);

        void fireSelect(ServerPlayer player);

        void reload(ServerPlayer player);

        void cancelReload(ServerPlayer player);

        void bolt(ServerPlayer player);

        void melee(ServerPlayer player);

        void crawl(ServerPlayer player, boolean crawl);

        void draw(ServerPlayer player, Supplier<ItemStack> itemStackSupplier);

        void shoot(ServerPlayer player, Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float chargeProgress);

        void unloadAmmo(ServerPlayer player);
    }

    private static final Delegate NOOP = new Delegate() {
        @Override
        public void aim(ServerPlayer player, boolean aim) {
            log("aim", player, aim);
        }

        @Override
        public void zoom(ServerPlayer player) {
            log("zoom", player);
        }

        @Override
        public void fireSelect(ServerPlayer player) {
            log("fireSelect", player);
        }

        @Override
        public void reload(ServerPlayer player) {
            log("reload", player);
        }

        @Override
        public void cancelReload(ServerPlayer player) {
            log("cancelReload", player);
        }

        @Override
        public void bolt(ServerPlayer player) {
            log("bolt", player);
        }

        @Override
        public void melee(ServerPlayer player) {
            log("melee", player);
        }

        @Override
        public void crawl(ServerPlayer player, boolean crawl) {
            log("crawl", player, crawl);
        }

        @Override
        public void draw(ServerPlayer player, Supplier<ItemStack> itemStackSupplier) {
            log("draw", player);
        }

        @Override
        public void shoot(ServerPlayer player, Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float chargeProgress) {
            log("shoot", player, timestamp, chargeProgress);
        }

        @Override
        public void unloadAmmo(ServerPlayer player) {
            log("unloadAmmo", player);
        }

        private static void log(String action, ServerPlayer player, Object... args) {
            if (LOGGER.isDebugEnabled()) {
                StringBuilder tail = new StringBuilder();
                for (Object arg : args) {
                    tail.append(", ").append(arg);
                }
                LOGGER.debug("[port] {}({}{}) 未接线：IGunOperator/GunOperator 尚未移植",
                        action, player.getScoreboardName(), tail);
            }
        }
    };


    /**
     * 真实实现：把每条网络消息转发给实体自己实现的 {@code IGunOperator}。
     *
     * <p>{@code MixinLivingEntityGunOperator} 已经在每个 {@code LivingEntity} 上装好了这个接口，
     * 所以这里不需要再持有任何状态，直接转换即可。</p>
     */
    private static final Delegate REAL = new Delegate() {
        private com.tacz.guns.api.entity.IGunOperator op(ServerPlayer player) {
            return com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(player);
        }

        @Override
        public void aim(ServerPlayer player, boolean aim) {
            op(player).aim(aim);
        }

        @Override
        public void zoom(ServerPlayer player) {
            op(player).zoom();
        }

        @Override
        public void fireSelect(ServerPlayer player) {
            op(player).fireSelect();
        }

        @Override
        public void reload(ServerPlayer player) {
            op(player).reload();
        }

        @Override
        public void cancelReload(ServerPlayer player) {
            op(player).cancelReload();
        }

        @Override
        public void bolt(ServerPlayer player) {
            op(player).bolt();
        }

        @Override
        public void melee(ServerPlayer player) {
            op(player).melee();
        }

        @Override
        public void crawl(ServerPlayer player, boolean crawl) {
            op(player).crawl(crawl);
        }

        @Override
        public void draw(ServerPlayer player, Supplier<ItemStack> itemStackSupplier) {
            op(player).draw(itemStackSupplier);
        }

        @Override
        public void shoot(ServerPlayer player, Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float chargeProgress) {
            op(player).shoot(pitch, yaw, timestamp, chargeProgress);
        }

        @Override
        public void unloadAmmo(ServerPlayer player) {
            op(player).unloadAmmo();
        }
    };

    private static volatile Delegate delegate = REAL;

    public static void setDelegate(Delegate newDelegate) {
        delegate = newDelegate == null ? NOOP : newDelegate;
    }

    public static boolean isWired() {
        return delegate != NOOP;
    }

    // ------------------------------------------------------------------
    // 与 IGunOperator 一一对应的转发
    // ------------------------------------------------------------------

    public static void aim(ServerPlayer player, boolean aim) {
        delegate.aim(player, aim);
    }

    public static void zoom(ServerPlayer player) {
        delegate.zoom(player);
    }

    public static void fireSelect(ServerPlayer player) {
        delegate.fireSelect(player);
    }

    public static void reload(ServerPlayer player) {
        delegate.reload(player);
    }

    public static void cancelReload(ServerPlayer player) {
        delegate.cancelReload(player);
    }

    public static void bolt(ServerPlayer player) {
        delegate.bolt(player);
    }

    public static void melee(ServerPlayer player) {
        delegate.melee(player);
    }

    public static void crawl(ServerPlayer player, boolean crawl) {
        delegate.crawl(player, crawl);
    }

    public static void draw(ServerPlayer player, Supplier<ItemStack> itemStackSupplier) {
        delegate.draw(player, itemStackSupplier);
    }

    public static void shoot(ServerPlayer player, Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float chargeProgress) {
        delegate.shoot(player, pitch, yaw, timestamp, chargeProgress);
    }

    public static void unloadAmmo(ServerPlayer player) {
        delegate.unloadAmmo(player);
    }

    /** 保留给调试指令 / 提示用。 */
    public static Component notWiredHint() {
        return Component.literal("[TACZ] 网络已联通，但 GunOperator 尚未接线");
    }

    private GunOperatorHooks() {
    }
}
