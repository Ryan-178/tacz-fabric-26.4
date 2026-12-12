package com.tacz.guns.api.event.common;

import com.tacz.guns.fabric.event.Event;
import com.tacz.guns.fabric.event.LogicalSide;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
/**
 * 枪械单次击发的事件。{@link GunShootEvent} 每次扣动扳机触发一次，连发则可能多次触发本事件。
 * 服务端在弹药校验和扣弹前触发，可以取消。成功击发通知请监听 {@link GunFirePostEvent}。
 */
public class GunFireEvent extends Event {
    private final LivingEntity shooter;
    private final ItemStack gunItemStack;
    private final LogicalSide logicalSide;

    public GunFireEvent(LivingEntity shooter, ItemStack gunItemStack, LogicalSide side) {
        this.shooter = shooter;
        this.gunItemStack = gunItemStack;
        this.logicalSide = side;
    }

    @Override
    public boolean isCancelable() {
        return true;
    }

    public LivingEntity getShooter() {
        return shooter;
    }

    public ItemStack getGunItemStack() {
        return gunItemStack;
    }

    public LogicalSide getLogicalSide() {
        return logicalSide;
    }
}
