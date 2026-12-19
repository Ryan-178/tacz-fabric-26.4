package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.index.CommonAttachmentVariantIndex;
import com.tacz.guns.resource.pojo.data.attachment.VariantData;
import net.minecraft.resources.Identifier;

/**
 * 客户端配件变体索引：同一个配件在不同枪上可以有不同外观（例如金 AK 的长枪管）。
 * 改装台用它判断某个变体是否适用于当前枪。
 */
public class ClientAttachmentVariantIndex {
    private final Identifier id;
    private final CommonAttachmentVariantIndex common;
    private final GunDisplayInstance display = new GunDisplayInstance();

    public ClientAttachmentVariantIndex(Identifier id, CommonAttachmentVariantIndex common) {
        this.id = id;
        this.common = common;
    }

    public Identifier getId() {
        return id;
    }

    public CommonAttachmentVariantIndex getCommon() {
        return common;
    }

    public VariantData getData() {
        return common == null ? null : common.getData();
    }

    public boolean appliesTo(Identifier attachmentId) {
        return common != null && common.appliesTo(attachmentId);
    }

    public float[] getZoom() {
        float[] zoom = display.getZoom();
        return zoom == null ? new float[]{1.0F} : zoom;
    }

    public GunDisplayInstance getDisplay() {
        return display;
    }
}
