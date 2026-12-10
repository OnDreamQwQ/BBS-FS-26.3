package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.vertex.PoseStack;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.Lighting;

import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import net.minecraft.client.Camera;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
/**
 * Off-screen 3D model preview target for the in-panel viewports (1.21.11 port).
 *
 * <p>The 1.21.6+ GUI is two-phase: {@code Screen.render} only RECORDS into a {@code GuiRenderState} that
 * composites later, and the 1.21.5 GPU rewrite removed imperative {@code RenderSystem.setProjectionMatrix(Matrix4f)}
 * / raw-FBO binding. Vanilla now draws 3D-into-GUI through {@code PictureInPictureRenderer}, whose registry is
 * closed (no Fabric hook). So this class reproduces that mechanism standalone: it renders the BBS cubic model
 * through a VANILLA entity {@code RenderType} (working shader + std140 UBO + lighting) into our own off-screen
 * colour+depth {@link GpuTexture}s via the {@link RenderSystem#outputColorTextureOverride}/{@code Depth} statics,
 * then the caller blits the colour texture back into the GUI via the existing {@code texturedBox(int)} bridge.</p>
 *
 * <p>Projection is BBS's perspective {@link mchorse.bbs_mod.camera.Camera#projection} uploaded through
 * {@link ProjectionMatrixBuffer} (the same path vanilla uses for the world); the model-view (camera rotation +
 * {@code -position} translation + element transform) is pushed onto {@link RenderSystem#getModelViewStack()};
 * per-model bone transforms are baked into the vertices by {@code CubicCubeRenderer}. Globals are saved/restored
 * around the draw so the surrounding 2D GUI is undisturbed.</p>
 *
 * <p>{@link #ACTIVE}/{@link #TEXTURE} form the gate that {@code ModelInstance.render} (and the BOBJ path) reads
 * to route cubic geometry into the BBS model layer keyed on {@link #TEXTURE}, bypassing the world's deferred
 * queue. It used to route into vanilla {@code entityCutoutNoCull} while the BBS layer was unported — CUTOUT's
 * missing blend is what made a faded model read "lighter" instead of transparent in previews.
 * {@code ModelFormRenderer.render3D} sets {@link #TEXTURE} to the adopted model texture while {@link #ACTIVE}.</p>
 *
 * TODO(1.21.11 render): verify at runtime (same-frame compositing of the imperative draw, FBO V-orientation,
 * ENTITY_IN_UI light direction vs the old setupLevelDiffuseLighting).
 */
public class ModelPreviewRenderer
{
    /* COPY_DST | COPY_SRC | TEXTURE_BINDING | RENDER_ATTACHMENT (mirrors vanilla Framebuffer's attachments:
     * usable as a render target AND sampled afterwards for the GUI blit). */
    private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC
        | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;

    /** Set true by the orchestrator around {@code renderUserModel} so the cubic path draws into a vanilla layer. */
    public static boolean ACTIVE = false;

    /**
     * The projection {@link #begin} bound, or null outside a preview. The GPU rewrite left no global
     * projection to read back, so anything that must know the matrix it is drawn through (the gizmo
     * lens) reads it here instead of falling back to the world's, which describes a different frame.
     * A copy, so the caller may keep mutating its own camera matrix after {@link #begin} returns.
     */
    public static Matrix4f PROJECTION = null;

    /** Adopted {@link net.minecraft.resources.Identifier} of the current model texture (set by {@code ModelFormRenderer}). */
    public static net.minecraft.resources.Identifier TEXTURE = null;

    /* The node collector of the frame that is currently painting an in-panel preview. Picture-in-picture
     * renderers receive one in renderToTexture(), and the GUI itself has no custom-geometry entry, so the
     * preview branches in ModelInstance / BOBJModelVAO submit through this instead of GuiSubmitStub. */
    public static net.minecraft.client.renderer.SubmitNodeCollector COLLECTOR = null;

    /* Preview geometry is built with the PiP stack ALREADY folded into the vertices (CubicRenderer and
     * BOBJModelVAO both transform while they write). Submitting it against that same stack applies the
     * base matrix twice: the model lands scaled and offset outside its cell, which reads as an empty
     * panel. Everything preview-related therefore submits against this identity. */
    public static final com.mojang.blaze3d.vertex.PoseStack IDENTITY = new com.mojang.blaze3d.vertex.PoseStack();

    private final ProjectionMatrixBuffer projection = new ProjectionMatrixBuffer("bbs_model_preview");

    /** The diffuse-light slice bound before {@link #begin} took over; {@link #end} restores it. */
    private com.mojang.renderpearl.api.buffers.GpuBufferSlice previousLights;
    private GpuTextureView previousColor;
    private net.minecraft.client.renderer.SubmitNodeCollector previousFallbackCollector;
    private GpuTextureView previousDepth;

    private GpuTexture color;
    private GpuTexture depth;
    private GpuTextureView colorView;
    private GpuTextureView depthView;
    private int width = -1;
    private int height = -1;

    private void resize(int w, int h)
    {
        if (this.color != null && this.width == w && this.height == h)
        {
            return;
        }

        this.releaseTextures();

        GpuDevice device = RenderSystem.getDevice();

        /* 26.3: createTexture(Supplier<String>, usage, GpuFormat, w, h, depthOrLayers, mipLevels). The colour
         * attachment keeps COPY_DST as well as COPY_SRC/TEXTURE_BINDING/RENDER_ATTACHMENT: begin() clears it
         * through clearColorAndDepthTextures, and the encoder rejects a colour texture without COPY_DST
         * ("Color texture must have USAGE_COPY_DST") rather than silently skipping the clear. */
        this.color = device.createTexture("bbs_preview_color", USAGE, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        this.depth = device.createTexture("bbs_preview_depth",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST, GpuFormat.D32_FLOAT, w, h, 1, 1);
        this.colorView = device.createTextureView(this.color);
        this.depthView = device.createTextureView(this.depth);

        this.width = w;
        this.height = h;
    }

    /**
     * Set up the off-screen 3D state and bind it as the active render target. Caller then draws the model
     * (cubic geometry routed through {@code RenderLayers.entityCutoutNoCull}) and finally calls {@link #end()}.
     */
    /**
     * Where the previewed geometry must be submitted.
     *
     * <p>Two callers drive previews: the dashboard/film PiP renderer, which hands over its own collector, and the
     * world-phase editor preview ({@code UIModelRenderer#renderModelToTexture}), which records into
     * {@link mchorse.bbs_mod.forms.QueueDispatch}'s queue while {@link #begin} has parked that queue's target on the
     * off-screen texture. Requiring {@link #COLLECTOR} alone made the world-phase path drop every vertex: the model
     * simply never reached the queue, and the panel stayed empty with nothing to log.</p>
     */
    private static int previewTraces;

    /**
     * One line per preview submission, capped: the in-panel preview has three independent gates
     * ({@link #ACTIVE} set by the PiP renderer, {@link #TEXTURE} set by {@code ModelFormRenderer.render3D},
     * and a non-null {@link #collector()}) plus the geometry itself, and "panel stays empty" looks the same
     * whichever one is false. Printing the real values once removes the guesswork.
     */
    public static void trace(String where, int vertices)
    {
        if (previewTraces >= 6)
        {
            return;
        }

        previewTraces++;

        org.slf4j.LoggerFactory.getLogger("BBS/preview").info(
            "[BBS-PREVIEW] " + where + " active=" + ACTIVE + " texture=" + TEXTURE
                + " collector=" + (COLLECTOR != null ? "pip" : (mchorse.bbs_mod.forms.QueueDispatch.queue() != null ? "queue" : "none"))
                + " vertices=" + vertices);
    }

    public static net.minecraft.client.renderer.SubmitNodeCollector collector()
    {
        return COLLECTOR != null ? COLLECTOR : mchorse.bbs_mod.forms.QueueDispatch.queue();
    }

    public void begin(int w, int h, Matrix4f projectionMatrix)
    {
        this.resize(w, h);

        /* The clear is NOT issued here: begin() runs during the world phase, where the level's render pass
         * is still open, and creating a clear command at that point throws "Close the existing render pass
         * before creating a new one". The off-screen target is cleared by the pass that QueueDispatch.flushNow
         * opens for it (clear colour 0 => fully transparent, so only the model's own pixels carry alpha and
         * the GUI_TEXTURED blit composites it over the panel). */

        RenderSystem.backupProjectionMatrix();
        /* 26.3: ProjectionMatrixBuffer is upload-on-demand and hands back a GpuBufferSlice; the old
         * set() upload point became getBuffer(Matrix4f). */
        /* 26.2+ renders with reversed-Z (near = 1, far = 0), while BBS' camera.projection is still the
         * OpenGL-style matrix (near = -1, far = +1). Uploading it unchanged puts the whole scene
         * outside the depth range — measured on the reference build: a model 1.9 blocks away lands at
         * 0.9948 and loses every depth test, i.e. the panel preview is empty. The reference fixes
         * this in Projektion.setzenUndUmkehren(); the matrix form is z' = (w - z) / 2, so m22 = -0.5
         * and m32 = 0.5, with x, y and w untouched (screen-space picking maths is unaffected). */
        Matrix4f reversed = new Matrix4f().m22(-0.5F).m32(0.5F).mul(projectionMatrix);

        RenderSystem.setProjectionMatrix(this.projection.getBuffer(reversed), ProjectionType.PERSPECTIVE);

        PROJECTION = new Matrix4f(reversed);

        /* Keep the GLOBAL model-view identity: the camera model-view is baked into the per-vertex
         * PoseStack (UIModelRenderer.createCameraStack) so positions reach the shader already in view
         * space. This matches vanilla entity rendering (ModelViewMat ~identity, camera in the position
         * matrix). Pushing the camera here instead left the model flat (ModelViewMat not applied as hoped). */
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();

        /* Snapshot the bound diffuse-light slice before taking it over. This bind used to LEAK: the
         * dashboard's in-panel previews run inside the world phase (screen.renderInWorld) BEFORE the
         * film's forms draw, so every immediate form draw of the frame shaded with the UI preview
         * profile, while the deferred translucency replay ran after something rebound the world
         * profile — a model's shading visibly jumped at the alpha == 1 boundary, because that is
         * exactly where a draw moves from immediate to deferred. Restore-the-snapshot, not a "known
         * good" value: the enclosing phase owns the choice, we only borrow the binding. */
        this.previousLights = RenderSystem.getShaderLights();

        Minecraft.getInstance().gameRenderer.lighting().setupFor(com.mojang.blaze3d.platform.Lighting.Entry.ENTITY_IN_UI);

        this.previousFallbackCollector = mchorse.bbs_mod.forms.renderers.FormRenderingContext.collectorFallback;
        mchorse.bbs_mod.forms.renderers.FormRenderingContext.collectorFallback = mchorse.bbs_mod.forms.QueueDispatch.storage();

        this.previousColor = mchorse.bbs_mod.forms.QueueDispatch.colorOverride;
        this.previousDepth = mchorse.bbs_mod.forms.QueueDispatch.depthOverride;
        mchorse.bbs_mod.forms.QueueDispatch.colorOverride = this.colorView;
        mchorse.bbs_mod.forms.QueueDispatch.depthOverride = this.depthView;
    }

    /** Restore all global render state mutated by {@link #begin}. */
    public void end()
    {
        /* Replaying through FeatureRenderDispatcher was the wrong vehicle for an off-screen target.
         *
         * The engine owns ONE reusable PreparedFrame per frame. Preparing it here (outside the frame,
         * from a client tick) and then failing inside renderAllFeatures left the encoder believing a
         * pass was still open - the NEXT frame's GUI extraction then died with "Close the existing
         * render pass before performing additional commands" the moment any new glyph needed baking.
         * That is how a preview bug turned into "opening the form palette crashes the client".
         *
         * The preview now stays empty (the target is still cleared, the panel still has its 2D
         * chrome) while the real fix - drawing the captured meshes with our own immediate pipeline
         * and our own pass, the way the reference draws its gizmos - is being written. No pass is
         * opened here, so nothing can leak into the next frame. */
        if (mchorse.bbs_mod.graphics.PreviewFlush.ENABLED)
        {
            mchorse.bbs_mod.forms.QueueDispatch.flush();
        }
        else
        {
            mchorse.bbs_mod.forms.QueueDispatch.discard();
        }

        if (!mchorse.bbs_mod.graphics.PreviewFlush.ENABLED && !mchorse.bbs_mod.graphics.PreviewFlush.reported)
        {
            mchorse.bbs_mod.graphics.PreviewFlush.reported = true;
            org.slf4j.LoggerFactory.getLogger("BBS/preview").warn(
                "[preview] deferred mesh replay is disabled until the immediate renderer lands - "
                    + "previews render their background only, no feature dispatcher is touched");
        }
        mchorse.bbs_mod.forms.QueueDispatch.colorOverride = this.previousColor;
        mchorse.bbs_mod.forms.QueueDispatch.depthOverride = this.previousDepth;
        mchorse.bbs_mod.forms.renderers.FormRenderingContext.collectorFallback = this.previousFallbackCollector;
        this.previousFallbackCollector = null;

        PROJECTION = null;

        if (this.previousLights != null)
        {
            RenderSystem.setShaderLights(this.previousLights);

            this.previousLights = null;
        }

        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    private static boolean reportedColorId;

    /**
     * Raw GL id of the off-screen colour texture, for blitting via {@code Batcher2D.texturedBox(int,...)}.
     *
     * <p>{@code device.createTexture()} hands back a renderpearl {@code GpuTexture}, and only the OpenGL
     * backend's implementation is a {@code GlTexture}. The old body cast blindly; an {@code IncompatibleClassChange}
     * there throws inside the world-phase preview pass, where the caller swallows it as "defensive", so the panel
     * stayed empty with no line in the log to explain it. Report the real class once instead.</p>
     */
    public int getColorGlId()
    {
        if (this.color instanceof GlTexture texture)
        {
            return texture.glId();
        }

        if (!reportedColorId)
        {
            reportedColorId = true;
            org.slf4j.LoggerFactory.getLogger("BBS/preview").error(
                "[BBS-PREVIEW] off-screen colour texture is " + (this.color == null ? "null" : this.color.getClass().getName())
                    + ", not a GlTexture, so the GUI blit cannot address it by GL id");

        }

        return -1;
    }

    public int getWidth()
    {
        return this.width;
    }

    public int getHeight()
    {
        return this.height;
    }

    private void releaseTextures()
    {
        if (this.colorView != null)
        {
            this.colorView.close();
            this.colorView = null;
        }

        if (this.depthView != null)
        {
            this.depthView.close();
            this.depthView = null;
        }

        if (this.color != null)
        {
            this.color.close();
            this.color = null;
        }

        if (this.depth != null)
        {
            this.depth.close();
            this.depth = null;
        }
    }

    public void close()
    {
        this.releaseTextures();
        this.projection.close();
        this.width = this.height = -1;
    }
}
