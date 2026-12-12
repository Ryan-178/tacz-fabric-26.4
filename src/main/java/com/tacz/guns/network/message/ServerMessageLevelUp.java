package com.tacz.guns.network.message;

import com.tacz.guns.fabric.network.BufHelper;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * 移植自 1.20.1：{@code buf.writeItemStack(gun, true)} → {@link BufHelper#writeItemStack}。
 *
 * <p>客户端逻辑放在 {@code client/network/ClientPacketHandlers}：common 侧任何 {@code Minecraft#player}
 * 之类的引用都会把 {@code LocalPlayer} 拖进常量池，Fabric 在专用服务端加载本类时会直接抛
 * “Cannot load class net.minecraft.client.player.LocalPlayer in environment type SERVER”。</p>
 *
 * <p>原版这里只会弹一个“升级”Toast，而 Toast 依赖 {@code GunLevelUpToast} + {@code GunLevelManager}
 * （都在玩法闭包里），且原代码本身就用注释屏蔽了这段逻辑，所以这里保持“收到但只记日志”的等价行为。</p>
 */
public class ServerMessageLevelUp {
    private final ItemStack gun;
    private final int level;

    public ServerMessageLevelUp(ItemStack gun, int level) {
        this.gun = gun;
        this.level = level;
    }

    public static void encode(ServerMessageLevelUp message, FriendlyByteBuf buf) {
        BufHelper.writeItemStack(buf, message.gun);
        buf.writeInt(message.level);
    }

    public static ServerMessageLevelUp decode(FriendlyByteBuf buf) {
        ItemStack gun = BufHelper.readItemStack(buf);
        int level = buf.readInt();
        return new ServerMessageLevelUp(gun, level);
    }

    public static void handle(ServerMessageLevelUp message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> onLevelUp(message));
        }
        context.setPacketHandled(true);
    }

    private static void onLevelUp(ServerMessageLevelUp message) {
        com.tacz.guns.client.network.ClientPacketHandlers.onGunLevelUp(message.level, message.gun);
    }

    public ItemStack getGun() {
        return this.gun;
    }

    public int getLevel() {
        return this.level;
    }
}
