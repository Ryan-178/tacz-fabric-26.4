package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.resource.pojo.AttachmentIndexPOJO;
import com.tacz.guns.resource.pojo.data.attachment.AttachmentData;
import net.minecraft.resources.Identifier;

/**
 * 客户端配件索引：服务端 {@link CommonAttachmentIndex} 的客户端视图 + 显示数据。
 *
 * <p>改装台要按 {@link #getType()} 分类摆槽位、按 {@link #getData()} 取改装数值，
 * 名字与 tooltip 也在这里；缺了它改装台只能是空列表。</p>
 */
public class ClientAttachmentIndex {
    private final Identifier id;
    private final CommonAttachmentIndex common;
    private final GunDisplayInstance display = new GunDisplayInstance();

    public ClientAttachmentIndex(Identifier id, CommonAttachmentIndex common) {
        this.id = id;
        this.common = common;
    }

    public Identifier getId() {
        return id;
    }

    public CommonAttachmentIndex getCommon() {
        return common;
    }

    private AttachmentIndexPOJO pojo() {
        return common == null ? null : common.getPojo();
    }

    public String getName() {
        AttachmentIndexPOJO pojo = pojo();
        return pojo == null || pojo.getName() == null ? "" : pojo.getName();
    }

    public String getTooltipKey() {
        AttachmentIndexPOJO pojo = pojo();
        return pojo == null ? "" : pojo.getTooltip();
    }

    public com.tacz.guns.api.item.attachment.AttachmentType getType() {
        return common == null ? null : common.getType();
    }

    public int getSort() {
        return common == null ? 0 : common.getSort();
    }

    public AttachmentData getData() {
        return common == null ? null : common.getData();
    }

    /** 瞄具倍率来自 display json 的 {@code zoom}，缺省 1.0。 */
    public float[] getZoom() {
        float[] zoom = display.getZoom();
        return zoom == null ? new float[]{1.0F} : zoom;
    }

    public GunDisplayInstance getDisplay() {
        return display;
    }
}
