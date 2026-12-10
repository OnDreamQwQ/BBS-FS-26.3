/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.api.GpuFormat;

public enum TextureFormat {
    RGBA_U8(GpuFormat.RGBA8_UNORM, 32856, 6408, 5121, 36064),
    /**
     * Compatibility constant: BBS2 dropped {@code RGB_U8}, but our FBO code still names it
     * ({@code BBSRendering}). Kept so the port stays call-site free — see docs/P2C0-COMPAT.md,
     * it is flagged there as "may not be a legal colour target on 26.3".
     */
    RGB_U8(GpuFormat.RGB8_UNORM, 32849, 6407, 5121, 36064),
    RGBA_F16(GpuFormat.RGBA16_FLOAT, 34842, 6408, 5126, 36064),
    RGBA_F32(GpuFormat.RGBA32_FLOAT, 34836, 6408, 5126, 36064),
    DEPTH_F24(GpuFormat.D32_FLOAT, 36012, 6402, 5126, 36096),
    DEPTH_STENCIL(GpuFormat.D32_FLOAT_S8_UINT, 36013, 34041, 36269, 33306);

    public final GpuFormat gpu;
    public final int internal;
    public final int format;
    public final int type;
    public final int attachment;

    private TextureFormat(GpuFormat gpu, int internal, int format, int type, int attachment) {
        this.gpu = gpu;
        this.internal = internal;
        this.format = format;
        this.type = type;
        this.attachment = attachment;
    }

    public boolean isDepth() {
        return this.gpu.hasDepthAspect();
    }

    public boolean isColor() {
        return this.attachment == 36064;
    }
}

