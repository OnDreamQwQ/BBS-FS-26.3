package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import mchorse.bbs_mod.graphics.texture.AdoptedTexture;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import net.minecraft.resources.Identifier;
import org.joml.Vector4fc;
import org.lwjgl.opengl.GL30;

import java.util.Optional;
import java.util.OptionalDouble;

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
 *
 * <p>The filter and wrap enums of this mod carry their raw GL constant ({@link TextureFilter#gl},
 * {@link TextureWrap#gl}) because 26.3's texture API speaks integers, and the depth attachment is
 * {@link TextureFormat#DEPTH_F24} -- this fork has no combined depth/stencil format, and the only
 * stencil user is {@code StencilFormFramebuffer}, which brings its own buffer.</p>
 */
public class FormFramebuffer extends Framebuffer
{
    public final int width;
    public final int height;

    private final Texture colorTexture;
    private final Texture depthTexture;

    public FormFramebuffer(int width, int height)
    {
        this.width = width;
        this.height = height;

        Texture color = new Texture();

        color.setSize(width, height);
        color.setFilter(TextureFilter.NEAREST.gl);
        color.setWrap(TextureWrap.CLAMP_TO_EDGE.gl);

        Texture depth = new Texture();

        depth.setFormat(TextureFormat.DEPTH_F24);
        depth.setSize(width, height);

        this.colorTexture = color;
        this.depthTexture = depth;

        /*
         * attach(Texture, int) is the 26.3 shape: the attachment point is explicit, there is no
         * attach(Texture) that guesses it. Depth goes to GL_DEPTH_ATTACHMENT, which is what
         * TextureFormat.DEPTH_F24.attachment already names.
         */
        this.attach(color, GL30.GL_COLOR_ATTACHMENT0);
        this.attach(depth, TextureFormat.DEPTH_F24.attachment);

        /*
         * Ownership, not deletion: delete() only frees the attachment textures of a framebuffer
         * that declares this, and this one owns both -- nothing else holds a reference to them.
         */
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
        return this.colorTexture.gpu();
    }

    public GpuTexture getDepth()
    {
        return this.depthTexture.gpu();
    }

    public GpuTextureView getColorView()
    {
        return this.colorTexture.view();
    }

    public GpuTextureView getDepthView()
    {
        return this.depthTexture.view();
    }

    public Texture getDepthTexture()
    {
        return this.depthTexture;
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

    /**
     * One pass into the colour attachment, {@code depth} wired in only when the caller asked for it
     * and the buffer has one. 26.3 no longer lets a render target open its own pass, so the encoder
     * comes in from the caller — the same shape the film and preview paths already submit.
     */
    public RenderPass createRenderPass(CommandEncoder encoder, String name, Optional<? extends Vector4fc> clearColor,
        OptionalDouble clearDepth)
    {
        Optional<Vector4fc> color = clearColor.map(value -> (Vector4fc) value);
        GpuTextureView depth = clearDepth.isPresent() ? this.getDepthView() : null;

        return depth == null
            ? encoder.createRenderPass(() -> name, this.getColorView(), color)
            : encoder.createRenderPass(() -> name, this.getColorView(), color, depth, clearDepth);
    }
}
