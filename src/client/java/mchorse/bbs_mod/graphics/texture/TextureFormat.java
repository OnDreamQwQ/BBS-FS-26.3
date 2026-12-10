/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.api.GpuFormat;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum TextureFormat
{
    RGBA_U8(GpuFormat.RGBA8_UNORM, 32856, 6408, 5121, 36064),
    RGBA_F16(GpuFormat.RGBA16_FLOAT, 34842, 6408, 5126, 36064),
    RGBA_F32(GpuFormat.RGBA32_FLOAT, 34836, 6408, 5126, 36064),
    DEPTH_F24(GpuFormat.D32_FLOAT, 36012, 6402, 5126, 36096),
    DEPTH_STENCIL(GpuFormat.D32_FLOAT_S8_UINT, 36013, 34041, 36269, 33306);

    public final GpuFormat gpu;
    public final int internal;
    public final int format;
    public final int type;
    public final int attachment;

    /**
     * Formats this backend actually accepted in the startup probe ({@link #probe}).
     *
     * <p>26.3's GL backend derives internal/external/type enums from {@code GlConst} and refuses a format
     * outright - at {@code createTexture}, before any attachment question - when one of the three is 0.
     * {@code RGB8_UNORM} is exactly that case ({@code glInternalId} has no entry), which is why the
     * former {@code RGB_U8} constant was removed instead of being mapped onto {@code RGBA8_UNORM}: a
     * compatibility constant would have kept claiming "no alpha" while allocating an alpha channel.</p>
     */
    private static final Set<TextureFormat> UNAVAILABLE = EnumSet.noneOf(TextureFormat.class);

    private TextureFormat(GpuFormat gpu, int internal, int format, int type, int attachment)
    {
        this.gpu = gpu;
        this.internal = internal;
        this.format = format;
        this.type = type;
        this.attachment = attachment;
    }

    public boolean isDepth()
    {
        return this.gpu.hasDepthAspect();
    }

    public boolean isColor()
    {
        return this.attachment == 36064;
    }

    public boolean isAvailable()
    {
        return !UNAVAILABLE.contains(this);
    }

    public static void markUnavailable(TextureFormat format)
    {
        UNAVAILABLE.add(format);
    }

    public static Set<TextureFormat> unavailable()
    {
        return Collections.unmodifiableSet(UNAVAILABLE);
    }

    /**
     * Asks the backend for a 1x1 texture per format, which is the only authoritative answer to "can this
     * format be allocated here". Runs once, on the client thread with the GL context current, so a format
     * that the backend rejects shows up in the log two seconds after launch instead of when some screen
     * happens to allocate it. Rejected formats are remembered and {@link Texture#allocate} falls back to
     * {@link #RGBA_U8} for them.
     */
    public static void probe()
    {
        for (TextureFormat format : values())
        {
            try
            {
                com.mojang.renderpearl.api.textures.GpuTexture texture = com.mojang.blaze3d.systems.RenderSystem.getDevice().createTexture(
                    "BBS format probe", 15, format.gpu, 1, 1, 1, 1
                );

                texture.close();
            }
            catch (Error | RuntimeException e)
            {
                markUnavailable(format);

                System.out.println("[BBS texture] format " + format + " (" + format.gpu + ") is not creatable on this backend: "
                    + e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }

        if (!UNAVAILABLE.isEmpty())
        {
            System.out.println("[BBS texture] unavailable texture formats: " + UNAVAILABLE);
        }
    }
}
