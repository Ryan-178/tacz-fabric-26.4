package com.tacz.guns.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.block.AmmoStorageBlock;
import com.tacz.guns.config.client.KeyConfig;
import com.tacz.guns.config.util.InteractKeyConfigRead;
import com.tacz.guns.mixin.client.MixinMinecraftAccessor;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ClientMessageAmmoStorageInteract;
import com.tacz.guns.network.message.ClientMessagePlayerZoom;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 枪械操作按键。
 *
 * <p>按键只在客户端注册；服务端不感知键位，收到的都是动作消息。</p>
 */
public final class TaczKeyMappings {
    public static final KeyMapping RELOAD = create("reload.desc", InputConstants.KEY_R);
    public static final KeyMapping FIRE_SELECT = create("fire_select.desc", InputConstants.KEY_B);
    public static final KeyMapping INSPECT = create("inspect.desc", InputConstants.KEY_Z);
    public static final KeyMapping BOLT = create("bolt.desc", InputConstants.KEY_X);
    public static final KeyMapping UNLOAD = create("unload.desc", InputConstants.KEY_U);
    public static final KeyMapping MELEE = create("melee.desc", InputConstants.KEY_V);
    /** 打开改装台（手持枪时可用）。 */
    public static final KeyMapping REFIT = create("refit.desc", InputConstants.KEY_G);
    /** 趴下/起身（受 KeyConfig.HoldToCrawl 控制是按住还是切换）。 */
    public static final KeyMapping CRAWL = create("crawl.desc", InputConstants.KEY_C);
    /** 持枪时与原版方块/实体交互。 */
    public static final KeyMapping INTERACT = create("interact.desc", InputConstants.KEY_O);
    /** 开镜时切换瞄具倍率档位。 */
    public static final KeyMapping ZOOM = create("zoom.desc", InputConstants.KEY_N);

    private TaczKeyMappings() {
    }

    public static void register() {
        KeyMappingHelper.registerKeyMapping(RELOAD);
        KeyMappingHelper.registerKeyMapping(FIRE_SELECT);
        KeyMappingHelper.registerKeyMapping(INSPECT);
        KeyMappingHelper.registerKeyMapping(BOLT);
        KeyMappingHelper.registerKeyMapping(UNLOAD);
        KeyMappingHelper.registerKeyMapping(MELEE);
        KeyMappingHelper.registerKeyMapping(REFIT);
        KeyMappingHelper.registerKeyMapping(CRAWL);
        KeyMappingHelper.registerKeyMapping(INTERACT);
        KeyMappingHelper.registerKeyMapping(ZOOM);
    }

    private static KeyMapping create(String name, int keyCode) {
        return new KeyMapping(
                "key.tacz." + name,
                InputConstants.Type.KEYBOARD,
                keyCode,
                KeyMapping.Category.GAMEPLAY);
    }

    private static void openRefit(LocalPlayer player) {
        if (!(player.getMainHandItem().getItem() instanceof IGun)) {
            return;
        }
        Minecraft.getInstance().setScreenAndShow(new com.tacz.guns.client.gui.GunRefitScreen());
    }

    private static boolean isInGame() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.mouseHandler.isMouseGrabbed();
    }

    public static void tick(LocalPlayer player) {
        if (player == null) {
            return;
        }
        // 左键开火（每 tick 判定，含按住/松开与半自动禁连发）。
        ShootKeyTick.tick(player);
        while (REFIT.consumeClick()) {
            openRefit(player);
        }
        var operator = IClientPlayerGunOperator.fromLocalPlayer(player);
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
        // 趴下/起身
        boolean holdToCrawl = KeyConfig.HOLD_TO_CRAWL.get();
        if (holdToCrawl) {
            boolean wantCrawl = isInGame() && CRAWL.isDown();
            if (wantCrawl != operator.isCrawl()) {
                operator.crawl(wantCrawl);
            }
        } else {
            while (CRAWL.consumeClick()) {
                operator.crawl(!operator.isCrawl());
            }
        }
        // 开镜倍率切换
        while (ZOOM.consumeClick()) {
            if (operator.isAim() && isInGame()) {
                NetworkHandler.CHANNEL.sendToServer(new ClientMessagePlayerZoom());
            }
        }
        // 持枪互动键
        while (INTERACT.consumeClick()) {
            handleInteract(player);
        }
        // 右键瞄准：按住即瞄准，松开即退出。
        Minecraft minecraft = Minecraft.getInstance();
        boolean holdingGun = IGun.getIGunOrNull(player.getMainHandItem()) != null;
        boolean wantAim = holdingGun && minecraft.options.keyUse.isDown() && minecraft.mouseHandler.isMouseGrabbed();
        if (wantAim != operator.isAim()) {
            operator.aim(wantAim);
        }
    }

    private static void handleInteract(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (!isInGame() || player.isSpectator() || !IGun.mainHandHoldGun(player)) {
            return;
        }
        HitResult hitResult = mc.hitResult;
        if (hitResult == null) {
            return;
        }
        if (hitResult instanceof BlockHitResult blockHitResult) {
            BlockPos blockPos = blockHitResult.getBlockPos();
            BlockState state = player.level().getBlockState(blockPos);
            if (state.getBlock() instanceof AmmoStorageBlock) {
                NetworkHandler.CHANNEL.sendToServer(new ClientMessageAmmoStorageInteract(blockPos));
                return;
            }
            if (InteractKeyConfigRead.canInteractBlock(state)) {
                ((MixinMinecraftAccessor) mc).tacz$startUseItem();
            }
        } else if (hitResult instanceof EntityHitResult entityHitResult) {
            if (InteractKeyConfigRead.canInteractEntity(entityHitResult.getEntity())) {
                ((MixinMinecraftAccessor) mc).tacz$startUseItem();
            }
        }
    }
}
