package com.tacz.guns.network.message;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.fabric.network.PacketContext;
import com.tacz.guns.network.NetworkHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/** 客户端提交激光配件的颜色（含枪身本体激光）。外观数据，服务端只做越界校验。 */
public class ClientMessageLaserColor {
    private final Map<AttachmentType, Integer> colorMap = new EnumMap<>(AttachmentType.class);
    private boolean applyGunColor = false;
    private int gunColor = 0;
    private int gunSlotIndex = -1;

    private ClientMessageLaserColor() {
    }

    public ClientMessageLaserColor(ItemStack gun, int gunSlotIndex, AttachmentType type, int color) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun != null && type != null) {
            this.colorMap.put(type, color);
            this.gunSlotIndex = gunSlotIndex;
        }
    }

    public ClientMessageLaserColor(ItemStack gun, int gunSlotIndex) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun != null) {
            for (AttachmentType type : AttachmentType.values()) {
                ItemStack attachment = iGun.getAttachment(gun, type);
                IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
                if (iAttachment != null && iAttachment.hasCustomLaserColor(attachment)) {
                    colorMap.put(type, iAttachment.getLaserColor(attachment));
                }
            }
            if (iGun.hasCustomLaserColor(gun)) {
                this.gunColor = iGun.getLaserColor(gun);
                this.applyGunColor = true;
            }
            this.gunSlotIndex = gunSlotIndex;
        }
    }

    public static void encode(ClientMessageLaserColor message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.colorMap.size());
        for (Map.Entry<AttachmentType, Integer> entry : message.colorMap.entrySet()) {
            buf.writeEnum(entry.getKey());
            buf.writeInt(entry.getValue());
        }
        buf.writeBoolean(message.applyGunColor);
        buf.writeInt(message.gunColor);
        buf.writeInt(message.gunSlotIndex);
    }

    public static ClientMessageLaserColor decode(FriendlyByteBuf buf) {
        ClientMessageLaserColor message = new ClientMessageLaserColor();
        int size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            message.colorMap.put(buf.readEnum(AttachmentType.class), buf.readInt());
        }
        message.applyGunColor = buf.readBoolean();
        message.gunColor = buf.readInt();
        message.gunSlotIndex = buf.readInt();
        return message;
    }

    public static void handle(ClientMessageLaserColor message, PacketContext context) {
        if (context.getReceptionSide() == PacketContext.ReceptionSide.SERVER) {
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null || message.gunSlotIndex == -1) {
                    return;
                }
                Inventory inventory = player.getInventory();
                if (message.gunSlotIndex < 0 || message.gunSlotIndex >= inventory.getContainerSize()) {
                    return;
                }
                ItemStack gunItem = inventory.getItem(message.gunSlotIndex);
                IGun iGun = IGun.getIGunOrNull(gunItem);
                if (iGun == null) {
                    return;
                }
                for (Map.Entry<AttachmentType, Integer> entry : message.colorMap.entrySet()) {
                    ItemStack attachment = iGun.getAttachment(gunItem, entry.getKey());
                    IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachment);
                    if (iAttachment != null) {
                        iAttachment.setLaserColor(attachment, entry.getValue());
                        // getAttachment 返回的是反序列化出来的快照，改完必须写回枪的数据组件才会生效。
                        iGun.installAttachment(gunItem, attachment);
                    }
                }
                if (message.applyGunColor) {
                    iGun.setLaserColor(gunItem, message.gunColor);
                }
                player.inventoryMenu.broadcastChanges();
                NetworkHandler.sendToClientPlayer(new ServerMessageRefreshRefitScreen(), player);
            });
        }
        context.setPacketHandled(true);
    }
}
