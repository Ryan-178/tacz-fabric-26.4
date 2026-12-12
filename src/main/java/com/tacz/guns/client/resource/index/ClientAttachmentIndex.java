package com.tacz.guns.client.resource.index;

/** <b>M5 占位类</b>：客户端索引（服务端不持有这些索引，见 MIGRATION.md 的客户端替身说明）。 */
public class ClientAttachmentIndex {
    public String getName() {
        return "";
    }

    public String getTooltipKey() {
        return "";
    }

    /** 改装数据；占位实现下没有数据，返回 null。 */
    public com.tacz.guns.resource.pojo.data.attachment.AttachmentData getData() {
        return null;
    }

    public float[] getZoom() {
        return new float[]{1.0F};
    }
}
