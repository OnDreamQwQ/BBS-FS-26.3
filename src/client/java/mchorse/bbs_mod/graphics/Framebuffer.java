package mchorse.bbs_mod.graphics;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlStateManager;

import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * Colour + depth target of the BBS side of the engine, ported from BBS 2.3.1.
 *
 * <p>26.3 has no ambient "current framebuffer": a draw happens inside a {@link RenderPass} the
 * backend builds out of {@link GpuTextureView}s, so {@link #createRenderPass} is the way in. The GL
 * {@code bind()}/{@code unbind()} pair survives only for the legacy paths that still push raw GL
 * state (the stencil picker); anything that draws through a pipeline must go through a render pass,
 * because an FBO bound by hand is never consulted by the new backend.</p>
 */
public class Framebuffer implements AutoCloseable
{
    private static final Map<GpuFormat, RenderPipeline> BLIT_PIPELINES = new EnumMap<>(GpuFormat.class);
    private static final Map<GpuFormat, RenderPipeline> OPAQUE_BLIT_PIPELINES = new EnumMap<>(GpuFormat.class);

    public int id = -1;
    public final List<Texture> textures = new ArrayList<>();

    private final Map<Texture, Integer> attachments = new HashMap<>();
    private final Map<Integer, Integer> attachedIds = new HashMap<>();

    private boolean deleteTextures;
    private boolean closed;

    public static void blit(GpuTextureView source, GpuTextureView destination, FilterMode filter)
    {
        blit(source, destination, filter, false);
    }

    public static void blitOpaque(GpuTextureView source, GpuTextureView destination, FilterMode filter)
    {
        blit(source, destination, filter, true);
    }

    private static void blit(GpuTextureView source, GpuTextureView destination, FilterMode filter, boolean opaque)
    {
        if (source.texture() == destination.texture())
        {
            throw new IllegalArgumentException("Cannot blit a texture onto itself");
        }

        Map<GpuFormat, RenderPipeline> pipelines = opaque ? OPAQUE_BLIT_PIPELINES : BLIT_PIPELINES;
        int mask = opaque ? 7 : 15;
        String name = opaque ? "pipeline/blit_opaque_" : "pipeline/blit_";
        RenderPipeline pipeline = pipelines.computeIfAbsent(destination.texture().getFormat(), format ->
            RenderPipeline.builder(new RenderPipeline.Snippet[0])
                .withLocation(Identifier.fromNamespaceAndPath("bbs", name + format.ordinal()))
                .withVertexShader("core/screenquad")
                .withFragmentShader("core/blit_screen")
                .withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(false)
                .withDepthStencilState(Optional.empty())
                .withColorTargetState(new ColorTargetState(Optional.empty(), format, mask))
                .build());

        Optional<Vector4fc> clearColor = opaque ? Optional.of(new Vector4f(0F, 0F, 0F, 1F)) : Optional.empty();

        CommandEncoder blit = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass pass = blit.createRenderPass(() -> "BBS framebuffer blit", destination, clearColor))
        {
            pass.setPipeline(mchorse.bbs_mod.client.BBSPipelineCache.compiled(pipeline));
            pass.setUniform("InSampler", source, RenderSystem.getSamplerCache().getClampToEdge(filter));
            pass.draw(3, 1, 0, 0);
        }
        finally
        {
            /* Submit releases the surface the encoder acquired (CommandEncoder has no close()). */
            mchorse.bbs_mod.forms.WorldMeshLane.submit(blit);
        }
    }

    public Framebuffer deleteTextures()
    {
        this.deleteTextures = true;

        return this;
    }

    /**
     * The colour attachment. Deliberately throws when there is none - returning null would move the
     * failure to an unrelated {@code createRenderPass} call far from the bug.
     */
    public Texture getMainTexture()
    {
        for (Texture texture : this.textures)
        {
            if (this.attachments.get(texture) == 36064)
            {
                return texture;
            }
        }

        throw new IllegalStateException("Framebuffer has no color texture");
    }

    public Texture getDepthTexture()
    {
        for (Texture texture : this.textures)
        {
            if (texture.getFormat().isDepth())
            {
                return texture;
            }
        }

        return null;
    }

    public Framebuffer attach(Texture texture)
    {
        return this.attach(texture, texture.getFormat().attachment);
    }

    public Framebuffer attach(Texture texture, int attachment)
    {
        if (this.closed)
        {
            throw new IllegalStateException("Cannot attach to a deleted framebuffer");
        }

        if (this.attachments.containsValue(attachment))
        {
            throw new IllegalArgumentException("Framebuffer attachment is already in use: " + attachment);
        }

        this.textures.add(texture);
        this.attachments.put(texture, attachment);

        return this;
    }

    public RenderPass createRenderPass(CommandEncoder encoder, String label, Optional<Vector4fc> clearColor, OptionalDouble clearDepth)
    {
        Texture depth = this.getDepthTexture();
        GpuTextureView depthView = depth == null ? null : depth.getTextureView();

        return encoder.createRenderPass(() -> label, this.getMainTexture().getTextureView(), clearColor, depthView, clearDepth);
    }

    public void applyClear()
    {
        this.clear();
        this.apply();
    }

    public void apply()
    {
        Texture texture = this.getMainTexture();

        this.bind();
        GlStateManager._viewport(0, 0, texture.width, texture.height);
    }

    public void clear()
    {
        this.clear(new Vector4f(0F), 0D);
    }

    public void clear(Vector4fc color, double depth)
    {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        Texture depthTexture = this.getDepthTexture();

        try
        {
            if (depthTexture == null)
            {
                /* Verified against 26.3: clearColorTexture(GpuTexture, Vector4fc) clears a colour target
                 * on its own, so no pass is opened here and no pass lifetime can leak. */
                encoder.clearColorTexture(this.getMainTexture().getTexture(), color);
            }
            else
            {
                encoder.clearColorAndDepthTextures(this.getMainTexture().getTexture(), color, depthTexture.getTexture(), depth);
            }
        }
        finally
        {
            mchorse.bbs_mod.forms.WorldMeshLane.submit(encoder);
        }
    }

    public void bind()
    {
        if (this.closed)
        {
            throw new IllegalStateException("Cannot bind a deleted framebuffer");
        }

        if (this.id < 0)
        {
            this.id = GlStateManager.glGenFramebuffers();
        }

        GlStateManager._glBindFramebuffer(36160, this.id);

        for (Texture texture : this.textures)
        {
            int attachment = this.attachments.get(texture);
            int id = texture.id;

            if (this.attachedIds.getOrDefault(attachment, -1) == id)
            {
                continue;
            }

            GlStateManager._glFramebufferTexture2D(36160, attachment, texture.target, id, 0);
            this.attachedIds.put(attachment, id);
        }
    }

    public void unbind()
    {
        GlStateManager._glBindFramebuffer(36160, 0);
    }

    public void resize(int w, int h)
    {
        for (Texture texture : this.textures)
        {
            texture.setSize(w, h);
        }
    }

    public void delete()
    {
        this.close();
    }

    @Override
    public void close()
    {
        this.closed = true;

        if (this.id >= 0)
        {
            GlStateManager._glDeleteFramebuffers(this.id);
            this.id = -1;
        }

        if (this.deleteTextures)
        {
            for (Texture texture : this.textures)
            {
                texture.delete();
            }
        }

        this.textures.clear();
        this.attachments.clear();
        this.attachedIds.clear();
    }
}
