package com.tacz.guns.mixin;

import com.tacz.guns.fabric.port.StackData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.4 的 {@code ItemStack} 组件是值语义，但组件值 {@code CompoundTag} 本身是可变对象。
 * 原版 {@code PatchedDataComponentMap#copy()} 是浅拷贝，导致 {@code ItemStack#copy()} 前后
 * 两个栈共享同一个 {@code tacz:gun_data} 引用：
 * <ul>
 *   <li>{@code ItemStack.matches(old, current)} 恒为 true —— 枪械弹匣/配件数据永远不会随
 *       容器槽位变更同步给客户端，也不会被存档差异检测捕获；</li>
 *   <li>服务端 {@code oldStack.copy()} 备份会被后续原地修改污染（改装前后对比、丢弃旧配件失效）。</li>
 * </ul>
 * 因此在每次 {@code ItemStack#copy()} 返回时把 TACZ 的 gun_data 深拷贝一份，恢复 1.20.1 的 NBT 拷贝语义。
 */
@Mixin(ItemStack.class)
public abstract class MixinItemStackGunDataCopy {
    @Inject(method = "copy()Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void tacz$deepCopyGunData(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack copy = cir.getReturnValue();
        if (copy == null || copy.isEmpty()) {
            return;
        }
        CompoundTag tag = copy.get(StackData.GUN_DATA);
        if (tag != null) {
            copy.set(StackData.GUN_DATA, tag.copy());
        }
    }
}
