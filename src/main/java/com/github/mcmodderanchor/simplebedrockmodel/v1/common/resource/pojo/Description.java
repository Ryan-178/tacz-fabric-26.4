package com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo;

import com.google.gson.annotations.SerializedName;

public class Description {
    @SerializedName("texture_height")
    private int textureHeight;

    @SerializedName("texture_width")
    private int textureWidth;

    @SerializedName("visible_bounds_height")
    private float visibleBoundsHeight;

    @SerializedName("visible_bounds_width")
    private float visibleBoundsWidth;

    @SerializedName("visible_bounds_offset")
    private float[] visibleBoundsOffset;

    /**
     * 覆盖模型声明的贴图尺寸。
     *
     * <p>枪包里有大量模型声明的 {@code texture_width/height} 是 128/256 的一半（作者导出了 2 倍分辨率的
     * PNG 却没改声明），UV 会按声明尺寸归一化，结果只采样到贴图左上角一小块黑区，
     * 表现就是「整把枪漆黑、局部暗红」。加载时用 PNG 的真实尺寸覆盖即可。</p>
     */
    public void setTextureSize(int width, int height) {
        this.textureWidth = width;
        this.textureHeight = height;
    }

    public int getTextureHeight() {
        return textureHeight;
    }

    public int getTextureWidth() {
        return textureWidth;
    }

    public float getVisibleBoundsHeight() {
        return visibleBoundsHeight;
    }

    public float getVisibleBoundsWidth() {
        return visibleBoundsWidth;
    }

    public float[] getVisibleBoundsOffset() {
        return visibleBoundsOffset;
    }
}
