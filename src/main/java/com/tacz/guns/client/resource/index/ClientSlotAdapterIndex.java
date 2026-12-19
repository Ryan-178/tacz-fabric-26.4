package com.tacz.guns.client.resource.index;

import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.index.CommonSlotAdapterIndex;
import com.tacz.guns.resource.pojo.data.attachment.SlotAdapterData;
import net.minecraft.resources.Identifier;

/** 客户端槽位适配器索引：改装台用它把瞄具架高到合适的皮轨高度。 */
public class ClientSlotAdapterIndex {
    private final Identifier id;
    private final CommonSlotAdapterIndex common;
    private final GunDisplayInstance display = new GunDisplayInstance();

    public ClientSlotAdapterIndex(Identifier id, CommonSlotAdapterIndex common) {
        this.id = id;
        this.common = common;
    }

    public Identifier getId() {
        return id;
    }

    public CommonSlotAdapterIndex getCommon() {
        return common;
    }

    public AttachmentType getSlot() {
        return common == null ? AttachmentType.NONE : common.getSlot();
    }

    public SlotAdapterData getData() {
        return common == null ? null : common.getData();
    }

    public int getSort() {
        return common == null ? 0 : common.getSort();
    }

    public boolean allowsAttachment(Identifier attachmentId) {
        return common != null && common.allowsAttachment(attachmentId);
    }

    public GunDisplayInstance getDisplay() {
        return display;
    }
}
