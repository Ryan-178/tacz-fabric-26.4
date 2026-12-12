package com.tacz.guns.mixin;

import com.tacz.guns.client.render.BedrockBlockEntityRenderer;
import com.tacz.guns.init.ModBlocks;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * 26.4 把方块实体渲染器做成了客户端注册表（{@code BlockEntityRenderers.bootstrap} 里写入），
 * 没有像 1.20.1 那样的静态注册方法，Fabric 也没有对应 hook。
 * 这里在 {@code createEntityRenderers} 返回时把 TACZ 的渲染器并进结果表。
 */
@Mixin(BlockEntityRenderers.class)
public abstract class MixinBlockEntityRenderers {

    @Inject(method = "createEntityRenderers", at = @At("RETURN"))
    private static void tacz$addRenderers(BlockEntityRendererProvider.Context context,
                                          CallbackInfoReturnable<Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>>> cir) {
        Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers = cir.getReturnValue();
        if (renderers == null) {
            return;
        }
        renderers.put(ModBlocks.STATUE_BE.get(),
                new BedrockBlockEntityRenderer<>(Identifier.fromNamespaceAndPath("tacz", "statue")));
        renderers.put(ModBlocks.GUN_SMITH_TABLE_BE.get(),
                new BedrockBlockEntityRenderer<>(Identifier.fromNamespaceAndPath("tacz", "gun_smith_table")));
    }
}
