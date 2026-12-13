package com.tacz.guns.mixin;

import com.tacz.guns.client.render.BedrockBlockEntityRenderer;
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

import java.util.Map;

/**
 * 26.4 把方块实体渲染器做成了客户端注册表，没有静态注册方法，Fabric 也没有对应 hook。
 * 这里在 {@code createEntityRenderers} 返回时把 TACZ 的渲染器并进结果表。
 *
 * <p><b>不要在这里用 {@code RegistryEntry.get()}。</b>这个方法跑在
 * {@code BuiltInClientRegistries} 的启动阶段，比「注册表内容真正成形」要早；
 * 拿不到时 {@code get()} 会抛 {@code IllegalStateException} 把整个客户端带崩。
 * 改成按 id 查注册表、拿不到就跳过：最坏结果是没有方块实体外观，而不是启动失败。</p>
 */
@Mixin(BlockEntityRenderers.class)
public abstract class MixinBlockEntityRenderers {

    // 同 MixinMenuScreens：static final 的初始化器会被丢弃，只能在方法内现算。

    @Inject(method = "createEntityRenderers", at = @At("RETURN"))
    private static void tacz$addRenderers(BlockEntityRendererProvider.Context context,
                                          CallbackInfoReturnable<Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>>> cir) {
        Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers = cir.getReturnValue();
        if (renderers == null) {
            return;
        }
        // 注意：方块实体类型的 id 与模型 id 不是一回事。BE 叫 tacz:gun_smith_table，
        // 模型在 geo_models/block/gun_smith_table.json，即 tacz:block/gun_smith_table。
        putRenderer(renderers, "gun_smith_table", "block/gun_smith_table");
        putRenderer(renderers, "attachment_workbench", "block/attachment_workbench");
        putRenderer(renderers, "ammo_workbench", "block/ammo_workbench");
    }

    private static void putRenderer(Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers,
                                    String blockEntityId, String modelPath) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(
                Identifier.fromNamespaceAndPath("tacz", blockEntityId));
        if (type == null) {
            return;
        }
        renderers.put(type, new BedrockBlockEntityRenderer<>(
                Identifier.fromNamespaceAndPath("tacz", modelPath)));
    }
}
