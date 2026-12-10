package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The engine's picture-in-picture renderer for the in-panel 3D model previews
 * ({@link ModelPreviewRenderState}).
 *
 * <p>Registered once, at construction of the vanilla {@code GuiRenderer} (see {@code GuiRendererMixin}), so
 * the engine knows what to do with the states that {@link UIModelRenderer#renderModel} records. It is the
 * BBS2 2.3.1 design: the GUI phase only <i>describes</i> the preview, and every GPU resource, render pass and
 * submit node collector involved in actually drawing it belongs to this class and to the engine's own
 * picture-in-picture phase. Nothing here touches a shared frame, which is what makes the old
 * "pass left open" crash structurally impossible.</p>
 *
 * <p>{@link #prepare} deliberately overrides the vanilla implementation instead of reusing it. The base
 * class assumes, and hard-codes, an <i>orthographic</i> projection plus a translate-and-scale pose stack —
 * that is right for a spinning item or a book, and wrong for a camera viewport: this preview needs the
 * element's perspective projection, and its geometry carries the model-view in its own vertices (see
 * {@link UIModelRenderer#createCameraStack}), so the global model-view has to be identity. The base also
 * renders every state into one texture, which would make several previews in one frame show the same last
 * image; here each {@code prepare} still reuses one target sized for the whole screen, but every state's
 * pass <i>clears</i> it, so the blit recorded for a state is composed immediately after that state's own
 * render and never mixes with another's — the picture the user sees is the picture that state drew.</p>
 */
public class ModelPreviewPipRenderer extends PictureInPictureRenderer<ModelPreviewRenderState>
{
    /**
     * Depth is cleared to 0, not 1: 26.3 renders with reversed-Z (see {@link #prepare}), where 0 is the far
     * plane and 1 is the near one, so a clear of 0 is "everything is still drawable". Same convention, same
     * value as the old preview pass and as {@code QueueDispatch.flushNow}.
     */
    private static final double CLEAR_DEPTH = 0D;

    /** Set once the engine has failed to execute our submission, so the log stays one stack trace. */
    private static boolean frameFailureReported;

    private static void reportFrameFailure(Throwable t)
    {
        if (frameFailureReported)
        {
            return;
        }

        frameFailureReported = true;

        org.slf4j.LoggerFactory.getLogger("BBS/preview").warn(
            "[BBS-PREVIEW] the engine failed to execute the preview's render features; this frame's preview is "
                + "dropped and later failures are silent", t);
    }

    private final ProjectionMatrixBuffer projection = new ProjectionMatrixBuffer("BBS model preview");
    private final SubmitNodeStorage storage = new SubmitNodeStorage();

    private GpuTexture colorTexture;
    private GpuTextureView colorView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private int width = -1;
    private int height = -1;

    @Override
    public Class<ModelPreviewRenderState> getRenderStateClass()
    {
        return ModelPreviewRenderState.class;
    }

    @Override
    protected String getTextureLabel()
    {
        return "bbs_model_preview";
    }

    @Override
    public void prepare(ModelPreviewRenderState state, GuiRenderState guiRenderState, FeatureRenderDispatcher dispatcher, int guiScale)
    {
        int w = Math.max(1, (state.x1() - state.x0()) * guiScale);
        int h = Math.max(1, (state.y1() - state.y0()) * guiScale);

        this.resize(w, h);

        /* What the projection was before this preview, so anything else the engine prepares afterwards
         * (the other picture-in-picture renderers, the world pass) is not left looking through our camera. */
        GpuBufferSlice previousProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType previousType = RenderSystem.getProjectionType();
        GpuBufferSlice previousLights = RenderSystem.getShaderLights();

        /* BBS's camera.projection is OpenGL-style (near -1, far +1), while 26.3 renders reversed-Z (near 1,
         * far 0). Uploading it untouched puts a model ~two blocks away past the far plane of every depth
         * test — the panel then draws nothing at all. z' = (w - z) / 2 is exactly reversed-Z, i.e. m22 = -0.5
         * and m32 = 0.5. Same fix, same numbers, as the old off-screen path. */
        Matrix4f reversed = new Matrix4f().m22(-0.5F).m32(0.5F).mul(state.renderer().camera.projection);

        RenderSystem.setProjectionMatrix(this.projection.getBuffer(reversed), ProjectionType.PERSPECTIVE);
        RenderSystem.setShaderLights(state.lights());

        /* Identity model-view for the whole window: the geometry is built with the camera baked into its
         * vertices, so the shader must not transform it again. Held across renderAllFeatures, which is why
         * this cannot live inside renderToTexture — that method has returned by the time the pass draws. */
        Matrix4fStack modelView = RenderSystem.getModelViewStack();

        modelView.pushMatrix();
        modelView.identity();

        boolean rendered = false;

        try
        {
            this.renderToTexture(state, new PoseStack(), this.storage);

            try (PreparedFrame frame = dispatcher.prepareFrame(this.storage);
                 RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                     () -> "bbs_model_preview",
                     this.colorView,
                     Optional.of(new Vector4f(0F, 0F, 0F, 0F)),
                     this.depthView,
                     OptionalDouble.of(CLEAR_DEPTH)))
            {
                RenderSystem.bindDefaultUniforms(pass);
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }

            rendered = true;
        }
        catch (Throwable t)
        {
            /* The engine draws whatever was submitted, after every method we own has returned, so a bad
             * submission surfaces here and — without this — inside "Render Frame", killing the game. One frame
             * of a missing panel is the right trade: warn once with the real cause, then drop this preview. */
            reportFrameFailure(t);
        }
        finally
        {
            modelView.popMatrix();

            RenderSystem.setProjectionMatrix(previousProjection, previousType);
            RenderSystem.setShaderLights(previousLights);
        }

        if (!rendered)
        {
            return;
        }

        /* 13-argument overload: it derives the element's bounds from the rect (the 14-argument one takes
         * them explicitly). The pose is the identity — the rect was recorded in screen coordinates already —
         * and the V range is flipped because the off-screen origin is bottom-up. */
        guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(this.colorView, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
            new Matrix3x2f(state.pose()),
            state.x0(), state.y0(), state.x1(), state.y1(),
            0F, 1F, 1F, 0F,
            -1,
            state.scissorArea()
        ));
    }

    /**
     * Collect the model. Everything BBS-specific happens in the element's own method: this call only has to
     * hand it the collector the engine prepared, which travels to the model through the BBS submit queue
     * ({@code QueueDispatch.pushQueue}) exactly like it does for the form-list thumbnails.
     */
    @Override
    protected void renderToTexture(ModelPreviewRenderState state, PoseStack stack, SubmitNodeCollector collector)
    {
        state.renderer().renderModelToPip(state, collector);
    }

    /**
     * Reuse one colour+depth target while the size holds, re-create it when the panel is resized. The
     * contents are cleared by each preview's own render pass, so no explicit clear is needed here.
     */
    private void resize(int w, int h)
    {
        if (this.colorTexture != null && this.width == w && this.height == h)
        {
            return;
        }

        this.closeTargets();

        GpuDevice device = RenderSystem.getDevice();

        this.colorTexture = device.createTexture(
            () -> "BBS model preview colour",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        this.colorView = device.createTextureView(this.colorTexture);
        this.depthTexture = device.createTexture(
            () -> "BBS model preview depth",
            GpuTexture.USAGE_RENDER_ATTACHMENT,
            GpuFormat.D32_FLOAT, w, h, 1, 1);
        this.depthView = device.createTextureView(this.depthTexture);

        this.width = w;
        this.height = h;
    }

    private void closeTargets()
    {
        if (this.colorView != null)
        {
            this.colorView.close();
            this.colorView = null;
        }

        if (this.colorTexture != null)
        {
            this.colorTexture.close();
            this.colorTexture = null;
        }

        if (this.depthView != null)
        {
            this.depthView.close();
            this.depthView = null;
        }

        if (this.depthTexture != null)
        {
            this.depthTexture.close();
            this.depthTexture = null;
        }

        this.width = -1;
        this.height = -1;
    }

    @Override
    public void close()
    {
        super.close();
        this.closeTargets();
        this.projection.close();
    }
}
