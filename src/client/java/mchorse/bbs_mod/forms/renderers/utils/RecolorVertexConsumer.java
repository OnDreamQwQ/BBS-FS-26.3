package mchorse.bbs_mod.forms.renderers.utils;
import net.minecraft.util.ARGB;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4fc;

public class RecolorVertexConsumer implements VertexConsumer
{
    /**
     * Apply a tint to one packed vertex color, for the writers that bypass this consumer's own
     * {@link #color(int, int, int, int)} — Sodium's intrinsic ones — where the tint has to be
     * folded into the packed int the writer is about to store. Returns it untouched with no tint.
     *
     * <p>That int is <b>ABGR</b>, not the ARGB every other packed color in BBS is: the attribute
     * is four bytes in RGBA order, so reading them back as one little-endian int puts red in the
     * lowest byte. Running it through {@code Color#set(int)} instead read the tint's red onto blue
     * and back — which mirrors a tint across the hue wheel (yellow painting cyan, orange painting
     * azure) while leaving green and magenta looking right.</p>
     */
    public static int tintPackedABGR(int color, Color tint)
    {
        if (tint == null)
        {
            return color;
        }

        int r = MathUtils.clamp((int) (tint.r * (color & 0xFF)), 0, 255);
        int g = MathUtils.clamp((int) (tint.g * (color >> 8 & 0xFF)), 0, 255);
        int b = MathUtils.clamp((int) (tint.b * (color >> 16 & 0xFF)), 0, 255);
        int a = MathUtils.clamp((int) (tint.a * (color >> 24 & 0xFF)), 0, 255);

        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    protected VertexConsumer consumer;
    protected Color color;

    public RecolorVertexConsumer(VertexConsumer consumer, Color color)
    {
        this.consumer = consumer;
        this.color = color;
    }

    
    public VertexConsumer addVertex(float x, float y, float z)
    {
        return this.consumer.addVertex(x, y, z);
    }

    
    public VertexConsumer addVertex(Matrix4fc matrix, float x, float y, float z)
    {
        return this.consumer.addVertex(matrix, x, y, z);
    }

    
    public VertexConsumer setColor(int red, int green, int blue, int alpha)
    {
        red = MathUtils.clamp((int) (this.color.r * red), 0, 255);
        green = MathUtils.clamp((int) (this.color.g * green), 0, 255);
        blue = MathUtils.clamp((int) (this.color.b * blue), 0, 255);
        alpha = MathUtils.clamp((int) (this.color.a * alpha), 0, 255);

        return this.consumer.setColor(red, green, blue, alpha);
    }

    
    public VertexConsumer setColor(int argb)
    {
        int alpha = (argb >> 24) & 0xFF;
        int red = (argb >> 16) & 0xFF;
        int green = (argb >> 8) & 0xFF;
        int blue = argb & 0xFF;

        return this.setColor(red, green, blue, alpha);
    }

    
    public VertexConsumer setUv(float u, float v)
    {
        return this.consumer.setUv(u, v);
    }

    
    public VertexConsumer setUv1(int u, int v)
    {
        return this.consumer.setUv1(u, v);
    }

    
    public VertexConsumer setUv2(int u, int v)
    {
        return this.consumer.setUv2(u, v);
    }

    
    public VertexConsumer setUv3(float u, float v)
    {
        return this.consumer.setUv3(u, v);
    }

    /**
     * 26.3 packs the overlay into one int; BBS callers still pass the two lightmap-style
     * coordinates, so pack them here the way vanilla used to (u high, v low).
     */
    public VertexConsumer overlay(int u, int v)
    {
        return this.setOverlay(((u & 0xFFFF) << 16) | (v & 0xFFFF));
    }

    
    public VertexConsumer setOverlay(int packed)
    {
        return this.consumer.setOverlay(packed);
    }

    /** Same packing story as {@link #overlay(int, int)} for the block/sky light pair. */
    public VertexConsumer light(int u, int v)
    {
        return this.setLight(((u & 0xFFFF) << 16) | (v & 0xFFFF));
    }

    
    public VertexConsumer setLight(int packed)
    {
        return this.consumer.setLight(packed);
    }

    
    public VertexConsumer setNormal(float x, float y, float z)
    {
        return this.consumer.setNormal(x, y, z);
    }

    
    public VertexConsumer setLineWidth(float width)
    {
        return this.consumer.setLineWidth(width);
    }
}
