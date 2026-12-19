package com.tacz.guns.mixin;

import com.tacz.guns.resource.ExternalGunPacks;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashMap;
import java.util.Map;

/** 把 {@code config/tacz/custom} 下的外部枪包注入资源包仓库。 */
@Mixin(PackRepository.class)
public abstract class MixinPackRepository {
    @Inject(method = "discoverAvailable", at = @At("RETURN"), cancellable = true)
    private void tacz$appendExternalGunPacks(CallbackInfoReturnable<Map<String, Pack>> cir) {
        Map<String, Pack> original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        Map<String, Pack> merged = new LinkedHashMap<>(original);
        ExternalGunPacks.appendPacks(merged);
        cir.setReturnValue(merged);
    }
}
