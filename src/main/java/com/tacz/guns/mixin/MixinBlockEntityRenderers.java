package com.tacz.guns.mixin;

import com.tacz.guns.client.render.BedrockBlockEntityRenderer;
import com.tacz.guns.client.render.block.GunDisplayCaseRenderer;
import com.tacz.guns.client.render.block.GunPegboardRenderer;
import com.tacz.guns.client.render.block.StatueRenderer;
import com.tacz.guns.client.render.block.TargetRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * 26.4 把方块实体渲染器做成了客户端注册表，没有静态注册方法，Fabric 也没有对应 hook。
 * 这里在 {@code createEntityRenderers} 返回时把 TACZ 的渲染器并进结果表。
 *
 * <p><b>坑一：返回的是 {@code ImmutableMap}。</b>{@code createEntityRenderers} 里是
 * {@code ImmutableMap.builder()...build()}，直接 {@code put} 会抛 {@code UnsupportedOperationException}。
 * 而这个方法跑在 {@code BuiltInClientRegistries.bootStrap} 里，异常一抛整个客户端注册表
 * bootstrap 就中断——字体、音效、GUI 纹理全部不加载，客户端表现为「菜单空空如也、一点声音都没有」，
 * 但又不崩（26.4 对 bootstrap 的异常是吞掉的）。所以必须先复制成可变 map 再 {@code setReturnValue}。</p>
 *
 * <p><b>坑二：不要在这里用 {@code RegistryEntry.get()}。</b>同一时机比注册表内容成形更早，
 * 拿不到就抛 {@code IllegalStateException}。按 id 查、拿不到就跳过，最坏是没有方块外观。</p>
 */
@Mixin(BlockEntityRenderers.class)
public abstract class MixinBlockEntityRenderers {

    @Inject(method = "createEntityRenderers", at = @At("RETURN"), cancellable = true)
    private static void tacz$addRenderers(BlockEntityRendererProvider.Context context,
                                          CallbackInfoReturnable<Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>>> cir) {
        Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        // 原表是不可变的，必须复制一份。
        Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> mutable = new HashMap<>(original);
        boolean changed = false;
        changed |= putRenderer(mutable, "gun_smith_table", "block/gun_smith_table");
        changed |= putDirect(mutable, "statue", new StatueRenderer());
        changed |= putDirect(mutable, "target", new TargetRenderer());
        changed |= putDirect(mutable, "gun_display_case", new GunDisplayCaseRenderer());
        changed |= putDirect(mutable, "gun_pegboard", new GunPegboardRenderer());
        if (changed) {
            cir.setReturnValue(mutable);
        }
    }

    /**
     * 注意：方块实体类型的 id 与模型 id 不是一回事。BE 叫 {@code tacz:gun_smith_table}，
     * 模型在 {@code geo_models/block/gun_smith_table.json}，即 {@code tacz:block/gun_smith_table}。
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean putDirect(Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers,
                                     String blockEntityId, BlockEntityRenderer<?, ?> renderer) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(
                Identifier.fromNamespaceAndPath("tacz", blockEntityId));
        if (type == null) {
            return false;
        }
        renderers.put(type, (BlockEntityRenderer) renderer);
        return true;
    }

    private static boolean putRenderer(Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers,
                                       String blockEntityId, String modelPath) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(
                Identifier.fromNamespaceAndPath("tacz", blockEntityId));
        if (type == null) {
            return false;
        }
        renderers.put(type, new BedrockBlockEntityRenderer<>(Identifier.fromNamespaceAndPath("tacz", modelPath)));
        return true;
    }
}
