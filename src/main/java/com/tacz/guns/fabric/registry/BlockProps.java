package com.tacz.guns.fabric.registry;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 26.4 的方块属性工厂。
 *
 * <p>26.4 要求 {@link BlockBehaviour.Properties} 在 {@code new Block(...)} 之前就知道自己的
 * {@link ResourceKey}——{@code effectiveDrops()} 会读它，没设就抛 {@code Block id not set}。
 * 而方块类的构造是无参的（供应商里直接 {@code new XxxBlock()}），拿不到注册 id。</p>
 *
 * <p>所以这里用 {@link DeferredRegister} 在调用供应商期间设置的线程本地 id 兜住：
 * 方块类把 {@code Properties.of()} 换成 {@code BlockProps.of()}，就能在构造前拿到 id。
 * 这比给方块类加构造参数侵入性小——那些类的签名和 1.20.1 保持一致，迁移成本才低。</p>
 */
public final class BlockProps {
    private static final ThreadLocal<ResourceKey<Block>> CURRENT = new ThreadLocal<>();

    private BlockProps() {
    }

    static void begin(ResourceKey<Block> key) {
        CURRENT.set(key);
    }

    static void end() {
        CURRENT.remove();
    }

    /** 等价于 {@code Properties.of()}，但会带上当前正在注册的方块 id。 */
    public static BlockBehaviour.Properties of() {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of();
        ResourceKey<Block> key = CURRENT.get();
        if (key != null) {
            properties.setId(key);
        }
        return properties;
    }

    /** 给非注册路径（例如测试代码）手动指定 id。 */
    public static BlockBehaviour.Properties of(ResourceKey<Block> key) {
        return BlockBehaviour.Properties.of().setId(key);
    }
}
