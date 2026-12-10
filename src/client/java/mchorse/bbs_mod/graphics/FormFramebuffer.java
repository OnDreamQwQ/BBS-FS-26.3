package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import mchorse.bbs_mod.graphics.texture.AdoptedTexture;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import net.minecraft.resources.Identifier;

/**
 * The off-screen colour + depth pair a framebuffer form draws itself into, handed out by
 * {@link FramebufferPool}.
 *
 * <p>It is a {@link Framebuffer} with the attachment set fixed at construction, so the render-pass
 * entry point ({@link #createRenderPass}), the clear path and the pool budget all come from the
 * BBS2 implementation instead of being re-invented here. The only piece that stays local is
 * {@link #getIdentifier()}: BBS's render layers name their Sampler0 by {@link Identifier}, and
 * {@link AdoptedTexture} bridges the colour texture's GL name into the vanilla texture manager
 * without copying it.</p>
 */
public class FormFramebuffer extends Framebuffer
{
    public final int width;
    public final int height;

    public FormFramebuffer(int width, int height)
    {
        this.width = width;
        this.height = height;

        Texture color = new Texture();

        color.setSize(width, height);
        color.setFilter(TextureFilter.NEAREST);
        color.setWrap(TextureWrap.CLAMP_TO_EDGE);

        Texture depth = new Texture();

        depth.setFormat(TextureFormat.DEPTH_STENCIL);
        depth.setSize(width, height);

        this.attach(color);
        this.attach(depth);
        this.deleteTextures();
    }

    public int getWidth()
    {
        return this.getMainTexture().width;
    }

    public int getHeight()
    {
        return this.getMainTexture().height;
    }

    public GpuTexture getColor()
    {
        return this.getMainTexture().getTexture();
    }

    public GpuTexture getDepth()
    {
        Texture depth = this.getDepthTexture();

        return depth == null ? null : depth.getTexture();
    }

    public GpuTextureView getColorView()
    {
        return this.getMainTexture().getTextureView();
    }

    public GpuTextureView getDepthView()
    {
        Texture depth = this.getDepthTexture();

        return depth == null ? null : depth.getTextureView();
    }

    /**
     * The vanilla id the finished picture is sampled by, adopted (zero-copy) from the colour
     * texture's GL name. NEAREST, like the buffer this replaces: the picture is drawn at the form's
     * own resolution and is meant to land on the quad texel for texel.
     */
    public Identifier getIdentifier()
    {
        Texture color = this.getMainTexture();

        return AdoptedTexture.identifier(color.id, color.width, color.height, false);
    }

    /** Colour + depth, four bytes each, for the pool's idle budget. */
    public long getBytes()
    {
        return (long) this.getWidth() * this.getHeight() * 8L;
    }
}
