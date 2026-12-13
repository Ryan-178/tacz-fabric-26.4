package com.tacz.guns.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/**
 * 枪械操作按键。
 *
 * <p>原版只区分「左键开火 / 右键瞄准」，其余动作在 1.20.1 里也是这几个默认键：</p>
 * <ul>
 *   <li>R 换弹　　B 切换开火模式　　Z 检视</li>
 *   <li>X 拉栓　　U 卸下弹匣　　　　V 近战</li>
 * </ul>
 *
 * <p>按键只在客户端注册；服务端不感知键位，收到的都是动作消息。</p>
 */
public final class TaczKeyMappings {
    public static final KeyMapping RELOAD = create("reload", InputConstants.KEY_R);
    public static final KeyMapping FIRE_SELECT = create("fire_select", InputConstants.KEY_B);
    public static final KeyMapping INSPECT = create("inspect", InputConstants.KEY_Z);
    public static final KeyMapping BOLT = create("bolt", InputConstants.KEY_X);
    public static final KeyMapping UNLOAD = create("unload", InputConstants.KEY_U);
    public static final KeyMapping MELEE = create("melee", InputConstants.KEY_V);
    /** 打开改装台（手持枪时可用）。 */
    public static final KeyMapping REFIT = create("refit", InputConstants.KEY_G);

    private TaczKeyMappings() {
    }

    /**
     * 注册按键。
     *
     * <p><b>必须由 {@code ClientModInitializer} 显式调用，不能写在静态初始化器里。</b>
     * 类是惰性加载的：之前把注册放在 {@code <clinit>}，第一次 {@link #tick} 时才触发，
     * 那时 {@code GameOptions} 已经建好，Fabric 直接抛
     * {@code IllegalStateException: GameOptions has already been initialised}，
     * 并升级成 {@code ExceptionInInitializerError} 把客户端带走。</p>
     */
    public static void register() {
        KeyMappingHelper.registerKeyMapping(RELOAD);
        KeyMappingHelper.registerKeyMapping(FIRE_SELECT);
        KeyMappingHelper.registerKeyMapping(INSPECT);
        KeyMappingHelper.registerKeyMapping(BOLT);
        KeyMappingHelper.registerKeyMapping(UNLOAD);
        KeyMappingHelper.registerKeyMapping(MELEE);
        KeyMappingHelper.registerKeyMapping(REFIT);
    }

    private static KeyMapping create(String name, int keyCode) {
        // 只构造、不注册：构造不碰 GameOptions，注册才会。
        return new KeyMapping(
                "key.tacz." + name,
                InputConstants.Type.KEYBOARD,
                keyCode,
                KeyMapping.Category.GAMEPLAY);
    }

    /** 打开改装台。 */
    private static void openRefit(net.minecraft.client.player.LocalPlayer player) {
        net.minecraft.world.item.ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof com.tacz.guns.api.item.IGun)) {
            return;
        }
        net.minecraft.client.Minecraft.getInstance().setScreenAndShow(new com.tacz.guns.client.gui.GunRefitScreen());
    }

    /** 触发本 tick 内所有被按下的枪械按键。 */
    public static void tick(net.minecraft.client.player.LocalPlayer player) {
        if (player == null) {
            return;
        }
        while (REFIT.consumeClick()) {
            openRefit(player);
        }
        var operator = com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(player);
        while (RELOAD.consumeClick()) {
            operator.reload();
        }
        while (FIRE_SELECT.consumeClick()) {
            operator.fireSelect();
        }
        while (INSPECT.consumeClick()) {
            operator.inspect();
        }
        while (BOLT.consumeClick()) {
            operator.bolt();
        }
        while (UNLOAD.consumeClick()) {
            operator.unloadAmmo();
        }
        while (MELEE.consumeClick()) {
            operator.melee();
        }

        // 右键瞄准：按住即瞄准，松开即退出。这里用按键状态而不是独立 mixin，
        // 因为瞄准是「持续状态」，每 tick 采一次比每次按下事件更可靠。
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        boolean holdingGun = com.tacz.guns.api.item.IGun.getIGunOrNull(player.getMainHandItem()) != null;
        boolean wantAim = holdingGun && minecraft.options.keyUse.isDown() && minecraft.mouseHandler.isMouseGrabbed();
        if (wantAim != operator.isAim()) {
            operator.aim(wantAim);
        }
    }
}
