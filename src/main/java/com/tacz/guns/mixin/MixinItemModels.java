package com.tacz.guns.mixin;

import com.mojang.serialization.MapCodec;
import com.tacz.guns.client.render.BedrockItemModelUnbaked;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4 的物品模型类型是注册表，没有静态注册方法。
 * 这里在 {@code ItemModels.bootstrap} 末尾把 {@code tacz:bedrock} 编码器写进注册表。
 */
@Mixin(ItemModels.class)
public abstract class MixinItemModels {

    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void tacz$registerBedrockItemModel(WritableRegistry<MapCodec<? extends ItemModel.Unbaked>> registry, CallbackInfo ci) {
        try {
            Registry.register(registry, Identifier.fromNamespaceAndPath("tacz", "bedrock"), BedrockItemModelUnbaked.CODEC);
            com.tacz.guns.GunMod.LOGGER.info("已注册物品模型编码器 tacz:bedrock");
        } catch (Throwable t) {
            com.tacz.guns.GunMod.LOGGER.error("注册物品模型编码器 tacz:bedrock 失败", t);
        }
    }
}
