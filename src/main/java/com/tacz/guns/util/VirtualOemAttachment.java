package com.tacz.guns.util;

import com.tacz.guns.fabric.port.StackData;

import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.TimelessAPI;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class VirtualOemAttachment {
    private static final String VIRTUAL_OEM_TAG = "VirtualOemAttachment";

    private VirtualOemAttachment() {
    }

    public static boolean isAllowedVirtualOem(Identifier gunId, Identifier attachmentId, AttachmentType type) {
        return TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> {
                    var builtInAttachment = index.getGunData().getBuiltInAttachments().get(type);
                    return builtInAttachment != null && builtInAttachment.getAttachments().contains(attachmentId);
                })
                .orElse(false);
    }

    public static boolean shouldShowIcon(Identifier gunId, Identifier attachmentId, AttachmentType type) {
        return TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> {
                    var builtInAttachment = index.getGunData().getBuiltInAttachments().get(type);
                    // 回退显示的配件已在枪上，不重复列入改装选项。
                    return builtInAttachment != null && builtInAttachment.getAttachments().contains(attachmentId)
                            && builtInAttachment.isShowIcon() && !attachmentId.equals(builtInAttachment.getDisplayAttachment());
                })
                .orElse(false);
    }

    public static boolean isBuiltinAttachment(Identifier attachmentId) {
        return TimelessAPI.getCommonAttachmentIndex(attachmentId)
                .map(index -> index.getPojo().isBuiltinAttachment())
                .orElse(false);
    }

    public static void mark(ItemStack attachmentStack) {
        StackData.getOrCreateTag(attachmentStack).putBoolean(VIRTUAL_OEM_TAG, true);
    }

    public static boolean isMarked(ItemStack attachmentStack) {
        CompoundTag tag = StackData.getTag(attachmentStack);
        return tag != null && tag.contains(VIRTUAL_OEM_TAG) && tag.getBooleanOr(VIRTUAL_OEM_TAG, false);
    }
}
