package com.tacz.guns.client.network;

import com.tacz.guns.GunMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 所有 S2C 报文里“需要客户端类型”的那一小段逻辑集中在这里。
 *
 * <p>为什么不写在消息类里：{@code Minecraft#player} 的静态类型是 {@code LocalPlayer}、
 * {@code Minecraft#level} 是 {@code ClientLevel}，只要出现在 common 侧类的常量池里，
 * 专用服务端加载该类时 Fabric 就会抛
 * “Cannot load class ... in environment type SERVER”。</p>
 */
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    /** 弹孔/火花：M5 的 {@code HitBlockEffectHandler} 落地前只记日志。 */
    public static void onBulletHitBlock(com.tacz.guns.network.message.ServerMessageBulletHitBlock message) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        com.tacz.guns.client.particle.HitBlockEffectHandler.handle(Minecraft.getInstance().level,
                message.getHitPos(), message.getDirection(), message.getBlockPos(),
                message.getAmmoId(), message.getGunId(), message.getGunDisplayId(), message.isIncendiary());
    }

    /** 对应 1.20.1 {@code ServerMessageLevelUp#onLevelUp} 里被注释掉的 Toast 逻辑。 */
    public static void onGunLevelUp(int level, ItemStack gun) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        GunMod.LOGGER.debug("[TACZ] 收到枪械升级包 level={} gun={}", level, gun);
        Minecraft.getInstance().gui.toastManager().addToast(
                new com.tacz.guns.client.gui.toast.GunLevelUpToast(level, gun));
        Minecraft.getInstance().player.sendOverlayMessage(Component.literal("§6[TACZ] 枪械升级 Lv." + level));
    }
}
