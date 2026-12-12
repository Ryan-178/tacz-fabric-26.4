package com.tacz.guns.network.message;

import com.tacz.guns.client.network.ClientPacketHandlers;
import com.tacz.guns.fabric.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * 移植自 1.20.1：{@code ServerMessageBulletHitBlock}。
 *
 * <p>子弹命中方块时下发，客户端据此在命中面生成弹孔/火花粒子。
 * 线格式与 1.20.1 完全一致（3 个 double + direction + BlockPos + 3 个字符串 + 布尔）。</p>
 */
public class ServerMessageBulletHitBlock {
    private final double hitX;
    private final double hitY;
    private final double hitZ;
    private final Direction direction;
    private final BlockPos blockPos;
    private final String ammoId;
    private final String gunId;
    private final String gunDisplayId;
    private final boolean incendiary;

    public ServerMessageBulletHitBlock(Vec3 hitPos, Direction direction, BlockPos blockPos,
                                       String ammoId, String gunId, String gunDisplayId, boolean incendiary) {
        this(hitPos.x, hitPos.y, hitPos.z, direction, blockPos, ammoId, gunId, gunDisplayId, incendiary);
    }

    public ServerMessageBulletHitBlock(double hitX, double hitY, double hitZ, Direction direction, BlockPos blockPos,
                                       String ammoId, String gunId, String gunDisplayId, boolean incendiary) {
        this.hitX = hitX;
        this.hitY = hitY;
        this.hitZ = hitZ;
        this.direction = direction;
        this.blockPos = blockPos;
        this.ammoId = ammoId;
        this.gunId = gunId;
        this.gunDisplayId = gunDisplayId;
        this.incendiary = incendiary;
    }

    public static void encode(ServerMessageBulletHitBlock message, FriendlyByteBuf buf) {
        buf.writeDouble(message.hitX);
        buf.writeDouble(message.hitY);
        buf.writeDouble(message.hitZ);
        buf.writeEnum(message.direction);
        buf.writeBlockPos(message.blockPos);
        buf.writeUtf(message.ammoId);
        buf.writeUtf(message.gunId);
        buf.writeUtf(message.gunDisplayId);
        buf.writeBoolean(message.incendiary);
    }

    public static ServerMessageBulletHitBlock decode(FriendlyByteBuf buf) {
        return new ServerMessageBulletHitBlock(
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readEnum(Direction.class), buf.readBlockPos(),
                buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean());
    }

    public static void handle(ServerMessageBulletHitBlock message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.CLIENT) {
            context.enqueueWork(() -> ClientPacketHandlers.onBulletHitBlock(message));
        }
        context.setPacketHandled(true);
    }

    public Vec3 getHitPos() {
        return new Vec3(this.hitX, this.hitY, this.hitZ);
    }

    public Direction getDirection() {
        return this.direction;
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    public String getAmmoId() {
        return this.ammoId;
    }

    public String getGunId() {
        return this.gunId;
    }

    public String getGunDisplayId() {
        return this.gunDisplayId;
    }

    public boolean isIncendiary() {
        return this.incendiary;
    }
}
