package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.shader.BBSGeometry;
import mchorse.bbs_mod.graphics.shader.BBSMesh;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * Draws a group of render commands into a pooled off-screen target and then composites that target
 * with one quad, ported from BBS 2.3.1.
 *
 * <p>Every pass here comes from {@link Framebuffer#createRenderPass}: 26.3 has no ambient framebuffer,
 * so {@code bind()} is never used. {@code Framebuffer.bind()} survives only for the legacy stencil
 * picker chain ({@code StencilFormFramebuffer}) - migrating that chain to render passes is a
 * prerequisite for deleting {@code bind()} entirely.</p>
 */
public final class BBSFramebufferDraw implements BBSRenderCommand
{
    private static final BBSGeometry QUAD = BBSGeometry.create(PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR, builder ->
    {
        builder.addVertex(-1F, -1F, 0F).setUv(0F, 0F).setColor(-1);
        builder.addVertex(1F, -1F, 0F).setUv(1F, 0F).setColor(-1);
        builder.addVertex(1F, 1F, 0F).setUv(1F, 1F).setColor(-1);
        builder.addVertex(-1F, 1F, 0F).setUv(0F, 1F).setColor(-1);
    });

    private final FramebufferPool pool;
    private final int width;
    private final int height;
    private final List<BBSRenderCommand> children;
    private final BBSMesh composite;

    private static void unpremultiply(CommandEncoder encoder, Framebuffer source, Framebuffer output)
    {
        TextureViewAndSampler texture = new TextureViewAndSampler(source.getMainTexture().getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        BBSShader.DrawState state = new BBSShader.DrawState(PrimitiveTopology.QUADS, false, Optional.empty(), Optional.empty(), output.getMainTexture().getFormat().gpu, 15);
        BBSMesh.Prepared mesh = new BBSMesh(QUAD, BBSShaders.getUnpremultiply(), state, Map.of("Sampler0", texture)).prepare(encoder);

        try (RenderPass pass = encoder.createRenderPass(() -> "BBS framebuffer alpha", output.getMainTexture().getTextureView(), Optional.empty()))
        {
            mesh.render(pass);
        }
    }

    public BBSFramebufferDraw(FramebufferPool pool, int width, int height, List<BBSRenderCommand> children, BBSMesh composite)
    {
        this.pool = pool;
        this.width = width;
        this.height = height;
        this.children = List.copyOf(children);
        this.composite = composite;
    }

    @Override
    public BBSFramebufferDraw transform(Matrix4fc projection, Matrix4fc modelView)
    {
        return new BBSFramebufferDraw(this.pool, this.width, this.height, this.children, this.composite.transform(projection, modelView));
    }

    @Override
    public void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        if (!this.composite.shouldRender())
        {
            return;
        }

        Framebuffer framebuffer = this.pool.get(this.width, this.height);
        Framebuffer resolved = null;

        try
        {
            BBSRendering.renderOffscreen(() ->
            {
                /* A clear-only pass: 26.3 clears a render target by opening a pass, there is no
                 * standalone "clear this framebuffer" call for the colour+depth pair. */
                RenderPass clear = framebuffer.createRenderPass(encoder, "BBS form clear", Optional.of(new Vector4f(0F)), OptionalDouble.of(0D));

                if (clear != null)
                {
                    clear.close();
                }

                BBSRenderContext.render(this.children, encoder, framebuffer.getMainTexture().getTextureView(), framebuffer.getDepthTexture().getTextureView(), null);
            });

            if (BBSRendering.isIrisWorldShadersEnabled())
            {
                Framebuffer output = resolved = this.pool.get(this.width, this.height);

                BBSRendering.renderOffscreen(() -> unpremultiply(encoder, framebuffer, output));
            }

            TextureViewAndSampler texture = new TextureViewAndSampler((resolved == null ? framebuffer : resolved).getMainTexture().getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            BBSMesh.Prepared prepared = this.composite.prepare(encoder, Map.of("Sampler0", texture));

            try (RenderPass pass = BBSTransparency.createPass(encoder, () -> "BBS framebuffer form", color, depth))
            {
                if (scissor != null)
                {
                    /* ScreenRectangle has no width()/height() on 26.3; derive them from the edges. */
                    pass.enableScissor(scissor.left(), scissor.top(), scissor.right() - scissor.left(), scissor.bottom() - scissor.top());
                }

                prepared.render(pass);
            }

            this.pool.release(framebuffer);

            if (resolved != null)
            {
                this.pool.release(resolved);
            }
        }
        catch (Throwable throwable)
        {
            this.pool.release(framebuffer);

            if (resolved != null)
            {
                this.pool.release(resolved);
            }

            throw throwable;
        }
    }
}
