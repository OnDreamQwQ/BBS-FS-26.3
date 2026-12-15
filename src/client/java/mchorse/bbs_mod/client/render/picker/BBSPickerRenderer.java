package mchorse.bbs_mod.client.render.picker;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.OptionalDouble;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.render.MeshReplay;
import mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.forms.renderers.utils.FormUeberlagerung;
import mchorse.bbs_mod.graphics.Bildfilter;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.utils.Gizmo;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * The colour-id picking layer for 26.3.
 *
 * <p>The 1.21.11 code bound the pick framebuffer and let every following draw land there. 26.3 has
 * no bound target: every pass names its own colour/depth textures, so the target is handed over
 * explicitly ({@link #setRenderTarget}) and every picker draw opens a pass of its own through this
 * class. The picker shaders write a 24-bit object id instead of a colour; the id is read back from
 * the colour texture by {@code StencilFormFramebuffer}.</p>
 *
 * <p>The picker pipelines are the ones from {@link ModelVAOPipeline} ({@code picker_models},
 * {@code picker_billboard}, ...): they declare four separate vertex bindings (position, normal,
 * UV0, light/UV2). The meshes handed to {@link #draw} come out of {@code BufferBuilder}s in the
 * ENTITY / POSITION_TEX_LIGHTMAP_COLOR interleaved layouts, so {@link #draw} repacks every vertex
 * into those four buffers. The per-vertex bone sub-index (ENTITY's UV2) ends up in the LIGHT
 * binding, where {@code picker_models.vsh} reads it as {@code texCoord2.x}.</p>
 */
public class BBSPickerRenderer
{
    private static final Vector4f WHITE = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector4fc CLEAR = new Vector4f(0F, 0F, 0F, 0F);
    private static final Matrix3f IDENTITY_NORMAL = new Matrix3f();
    private static final long LOG_LIMIT = 8L;

    /** GPU buffers of recent picker draws; the GPU may still be reading them when the next one is built. */
    private static final ArrayDeque<GpuBuffer> SCRATCH = new ArrayDeque<>();

    private static long logCount;

    private static GpuSampler pickSampler;

    private static int target;
    private static int highlightColor = 0xFFFFFFFF;

    private static Matrix4f projectionOverride;

    private static GpuTextureView targetColor;
    private static GpuTextureView targetDepth;

    private static GpuTextureView sampler0View;
    private static GpuSampler sampler0;

    private BBSPickerRenderer()
    {}

    public static void setProjectionOverride(Matrix4f projection)
    {
        projectionOverride = projection;
    }

    public static Matrix4f getProjectionOverride()
    {
        return projectionOverride;
    }

    public static void setRenderTarget(GpuTextureView color, GpuTextureView depth)
    {
        targetColor = color;
        targetDepth = depth;
    }

    public static void clearRenderTarget()
    {
        targetColor = null;
        targetDepth = null;
    }

    public static GpuTextureView getRenderTargetColor()
    {
        return targetColor;
    }

    public static GpuTextureView getRenderTargetDepth()
    {
        return targetDepth;
    }

    public static void setSampler0(GpuTextureView view, GpuSampler sampler)
    {
        sampler0View = view;
        sampler0 = sampler;
    }

    public static void setSampler0(Texture texture)
    {
        /* 26.3 has no Texture.textureView/sampler fields. A BBS texture reaches the GPU through the
         * AdoptedTexture bridge (that is what Batcher2D already draws with), so resolve the vanilla
         * AbstractTexture it registered and take its view/sampler from there. */
        if (texture == null)
        {
            sampler0View = null;
            sampler0 = null;

            return;
        }

        net.minecraft.client.renderer.texture.AbstractTexture adopted = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(mchorse.bbs_mod.graphics.texture.AdoptedTexture.identifier(texture));

        sampler0View = adopted.getTextureView();
        sampler0 = adopted.getSampler();
    }

    public static void setSampler0(Identifier adopted)
    {
        sampler0View = null;
    }

    public static void setTarget(int target)
    {
        BBSPickerRenderer.target = target;
    }

    public static int getTarget()
    {
        return target;
    }

    public static void setHighlightColor(int highlightColor)
    {
        BBSPickerRenderer.highlightColor = highlightColor;
    }

    public static int getHighlightColor()
    {
        return highlightColor;
    }

    /** The projection the current pass draws through: an explicit override, else the world's (the
     *  matrix the last world/film pass uploaded — the same stand-in {@link Gizmo} uses). */
    private static Matrix4f currentProjection()
    {
        if (projectionOverride != null)
        {
            return projectionOverride;
        }

        return BBSRendering.getWorldProjection();
    }

    private static void keep(GpuBuffer buffer)
    {
        SCRATCH.addLast(buffer);

        /* Two frames of draws per editor could be a few hundred small buffers; keep a generous
         * window so nothing the GPU is still reading gets closed, trim the rest. */
        while (SCRATCH.size() > 256)
        {
            SCRATCH.removeFirst().close();
        }
    }

    private static void logOnce(String message)
    {
        if (logCount++ < LOG_LIMIT)
        {
            System.out.println("[BBS pick] " + message);
        }
    }

    /**
     * Draw a picker mesh (entity-style interleaved {@link MeshData}) through the picker pipeline.
     * The mesh is released here: BBS' Tesselator is one shared ByteBufferBuilder and an unclosed
     * result keeps its slice alive until the 2 GB ceiling throws.
     */
    public static void draw(RenderPipeline pipeline, MeshData buffer, Matrix4f modelView)
    {
        if (buffer == null)
        {
            return;
        }

        try
        {
            if (pipeline == null || targetColor == null || targetDepth == null || modelView == null || sampler0View == null)
            {
                logOnce("draw skipped pipeline=" + (pipeline != null) + " target=" + (targetColor != null)
                    + " modelView=" + (modelView != null) + " sampler0=" + (sampler0View != null));

                return;
            }

            submit(buffer, pipeline, modelView, currentProjection(), true, targetColor, targetDepth, false);
        }
        finally
        {
            buffer.close();
        }
    }

    /** Draw handle ids (vertex colours, position+colour format) through the gizmo's pick pipeline. */
    public static void drawColorId(RenderPipeline pipeline, MeshData buffer, Matrix4f modelView)
    {
        if (buffer == null)
        {
            return;
        }

        try
        {
            if (pipeline == null || targetColor == null || targetDepth == null || modelView == null)
            {
                logOnce("color-id draw skipped pipeline=" + (pipeline != null) + " target=" + (targetColor != null));

                return;
            }

            submit(buffer, pipeline, modelView, currentProjection(), false, targetColor, targetDepth, false);
        }
        finally
        {
            buffer.close();
        }
    }

    /**
     * Recolour the picked id in the pick texture into a separate highlight target (the caller blits
     * it over its viewport). The filter is the existing picker_preview shader (see Bildfilter), run
     * over the raw GPU textures the stencil framebuffer owns.
     */
    public static boolean drawHighlight(GpuTextureView source, GpuTextureView target, int w, int h, int index, int highlightColor)
    {
        if (source == null || target == null || index <= 0)
        {
            return false;
        }

        if (pickSampler == null)
        {
            /* Nearest: the pick texture holds integer ids, a filtered read would blend two ids. */
            pickSampler = RenderSystem.getDevice().createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        }

        Bildfilter.kennungHervorheben(source, pickSampler, target, target.texture(), index, highlightColor);

        return true;
    }

    /** Draw the trackball sphere's glow (position+colour) into the gizmo's highlight target. */
    public static boolean drawGeometryHighlight(MeshData buffer, GpuTextureView target, Matrix4f modelView, Matrix4f projection)
    {
        if (buffer == null || target == null || modelView == null || projection == null)
        {
            return false;
        }

        try
        {
            submit(buffer, Gizmo.GIZMO_PIPELINE, modelView, projection, false, target, null, true);

            return true;
        }
        finally
        {
            buffer.close();
        }
    }

    /**
     * Open one pass into {@code color}/{@code depth} and draw {@code buffer}.
     *
     * @param modelUniform true for the picker pipelines built by {@link ModelVAOPipeline}: they bind
     *                     four vertex buffers plus the ModelInfo block and Sampler0/1/2. false for
     *                     the position+colour gizmo pipeline, which takes the mesh as it is.
     */
    private static void submit(MeshData buffer, RenderPipeline pipeline, Matrix4f modelView, Matrix4f projection,
        boolean modelUniform, GpuTextureView color, GpuTextureView depth, boolean clearColor)
    {
        MeshData.DrawState state = buffer.drawState();
        int count = state.vertexCount();

        if (count <= 0 || state.indexCount() <= 0)
        {
            return;
        }

        GpuDevice device = RenderSystem.getDevice();

        /* All uploads and UBO writes FIRST: the command encoder rejects buffer writes while a pass is
         * open, and ModelInfo is a transient upload. */
        GpuBuffer projectionBuffer = device.createBuffer(() -> "bbs:picker_projection",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 64);

        try (GpuBufferSlice.MappedView view = projectionBuffer.slice().map(false, true))
        {
            Std140Builder.intoBuffer(view.data()).putMat4f(projection);
        }

        keep(projectionBuffer);

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, WHITE);

        GpuBufferSlice block = null;
        GpuBuffer posBuffer = null;
        GpuBuffer normalBuffer = null;
        GpuBuffer uvBuffer = null;
        GpuBuffer lightBuffer = null;
        GpuBuffer vertexBuffer = null;
        GpuSampler glatt = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        if (modelUniform)
        {
            ByteBuffer pos = ByteBuffer.allocateDirect(count * 12).order(ByteOrder.nativeOrder());
            ByteBuffer nor = ByteBuffer.allocateDirect(count * 12).order(ByteOrder.nativeOrder());
            ByteBuffer uv = ByteBuffer.allocateDirect(count * 8).order(ByteOrder.nativeOrder());
            ByteBuffer light = ByteBuffer.allocateDirect(count * 8).order(ByteOrder.nativeOrder());

            VertexFormat format = state.format();
            int stride = format.getVertexSize();
            ByteBuffer data = buffer.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());

            for (int i = 0; i < count; i++)
            {
                int base = i * stride;
                float[] p = MeshReplay.element(format, data, base, "Position");
                float[] n = MeshReplay.element(format, data, base, "Normal");
                float[] t = MeshReplay.element(format, data, base, "UV0");
                float[] l = MeshReplay.element(format, data, base, "UV2");

                if (p != null && p.length >= 3)
                {
                    pos.putFloat(p[0]).putFloat(p[1]).putFloat(p[2]);
                }
                else
                {
                    pos.putFloat(0F).putFloat(0F).putFloat(0F);
                }

                if (n != null && n.length >= 3)
                {
                    nor.putFloat(n[0]).putFloat(n[1]).putFloat(n[2]);
                }
                else
                {
                    nor.putFloat(0F).putFloat(1F).putFloat(0F);
                }

                if (t != null && t.length >= 2)
                {
                    uv.putFloat(t[0]).putFloat(t[1]);
                }
                else
                {
                    uv.putFloat(0F).putFloat(0F);
                }

                if (l != null && l.length >= 2)
                {
                    /* UV2 carries the per-vertex bone sub-index (CubicCubeRenderer#setLight with a
                     * StencilMap) or the lightmap for billboards; keep the raw 16-bit pair. */
                    int packed = MeshReplay.pack(l[0], l[1]);

                    light.putInt(packed & 0xFFFF).putInt((packed >>> 16) & 0xFFFF);
                }
                else
                {
                    light.putInt(0).putInt(0);
                }
            }

            pos.flip();
            nor.flip();
            uv.flip();
            light.flip();

            posBuffer = device.createBuffer(() -> "bbs:picker_position", GpuBuffer.USAGE_VERTEX, pos);
            normalBuffer = device.createBuffer(() -> "bbs:picker_normal", GpuBuffer.USAGE_VERTEX, nor);
            uvBuffer = device.createBuffer(() -> "bbs:picker_uv", GpuBuffer.USAGE_VERTEX, uv);
            lightBuffer = device.createBuffer(() -> "bbs:picker_light", GpuBuffer.USAGE_VERTEX, light);

            keep(posBuffer);
            keep(normalBuffer);
            keep(uvBuffer);
            keep(lightBuffer);

            /* Modus.y = base id for this picker draw (FormRenderer#setupTarget); the shader adds the
             * per-vertex sub-index from UV2.x. */
            block = ModelVAORenderer.blockScheibeFuer(IDENTITY_NORMAL, 0xF000F0, 0xFFFF, 0, target);
        }
        else
        {
            vertexBuffer = device.createBuffer(() -> "bbs:picker_vertices", GpuBuffer.USAGE_VERTEX, buffer.vertexBuffer());

            keep(vertexBuffer);
        }

        ByteBuffer indexBytes = buffer.indexBuffer();
        GpuBuffer indexBuffer;
        IndexType indexType;

        if (indexBytes != null)
        {
            indexBuffer = device.createBuffer(() -> "bbs:picker_index", GpuBuffer.USAGE_INDEX, indexBytes);
            indexType = state.indexType();

            keep(indexBuffer);
        }
        else
        {
            RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(state.primitiveTopology());

            indexBuffer = sequential.getBuffer(state.indexCount());
            indexType = sequential.type();
        }

        CommandEncoder encoder = device.createCommandEncoder();

        try (RenderPass pass = depth == null
            ? encoder.createRenderPass(() -> "bbs:picker", color, clearColor ? Optional.<Vector4fc>of(CLEAR) : Optional.<Vector4fc>empty())
            : encoder.createRenderPass(() -> "bbs:picker", color, clearColor ? Optional.<Vector4fc>of(CLEAR) : Optional.<Vector4fc>empty(),
                depth, OptionalDouble.empty()))
        {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("Projection", projectionBuffer.slice());

            if (modelUniform)
            {
                pass.setUniform(ModelVAOPipeline.MODELL_BLOCK, block);
                pass.setUniform("Sampler0", sampler0View, sampler0);

                /* The picker pipelines are built by ModelVAOPipeline.bauen and declare the whole
                 * model bind group (Sampler0/1/2) - an incomplete group makes the pass draw nothing. */
                pass.setUniform("Sampler1", FormUeberlagerung.view(), glatt);
                pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(), glatt);

                pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_POSITION, posBuffer.slice());
                pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_NORMALE, normalBuffer.slice());
                pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_UV0, uvBuffer.slice());
                pass.setVertexBuffer(ModelVAOPipeline.BINDUNG_LICHT, lightBuffer.slice());
            }
            else
            {
                pass.setVertexBuffer(0, vertexBuffer.slice());
            }

            pass.setIndexBuffer(indexBuffer, indexType);
            pass.drawIndexed(state.indexCount(), 1, 0, 0, 0);
        }
    }
}
