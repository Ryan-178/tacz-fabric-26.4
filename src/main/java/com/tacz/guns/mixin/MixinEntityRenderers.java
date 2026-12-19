package com.tacz.guns.mixin;

import com.tacz.guns.client.render.entity.EntityBulletRenderer;
import com.tacz.guns.client.render.entity.TargetMinecartRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * 26.4 把实体渲染器也改成了客户端注册表（{@code EntityRenderers.bootstrap}），没有静态 register 方法。
 * 和 {@link MixinBlockEntityRenderers} 一样在 {@code createEntityRenderers} 返回时把自己的渲染器合进去。
 *
 * <p>缺了它：子弹实体一出现，{@code EntityRenderDispatcher.shouldRender} 对 null 渲染器 NPE，
 * 客户端整个渲染帧崩掉——表现就是「开枪后必崩」。</p>
 */
@Mixin(EntityRenderers.class)
public abstract class MixinEntityRenderers {

    @Inject(method = "createEntityRenderers", at = @At("RETURN"), cancellable = true)
    private static void tacz$addEntityRenderers(EntityRendererProvider.Context context,
                                                CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?, ?>>> cir) {
        Map<EntityType<?>, EntityRenderer<?, ?>> original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        Map<EntityType<?>, EntityRenderer<?, ?>> mutable = new HashMap<>(original);
        boolean changed = false;

        EntityType<?> bullet = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("tacz", "bullet"));
        if (bullet != null) {
            mutable.put(bullet, new EntityBulletRenderer(context));
            changed = true;
        }
        EntityType<?> minecart = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("tacz", "target_minecart"));
        if (minecart != null) {
            mutable.put(minecart, new TargetMinecartRenderer(context));
            changed = true;
        }
        if (changed) {
            cir.setReturnValue(mutable);
        }
    }
}
