package mchorse.bbs_mod.graphics.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import mchorse.bbs_mod.graphics.BBSRenderContext;

import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

import org.joml.Matrix3x2f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The picture-in-picture renderer for {@link BBSGuiRenderState}, i.e. BBS2 2.3.1's
 * {@code mchorse.bbs_mod.graphics.gui.BBSGuiRenderer}.
 *
 * <p>BBS2 never renders a GUI 3D surface through the engine's own submit collectors. The GUI phase builds
 * a {@link BBSRenderContext}, the model code captures its meshes into it, and {@code snapshot()} produces
 * the draw list that goes into the state. This renderer owns the other half: an offscreen colour/depth
 * pair, and one call to {@link BBSRenderContext#render} that replays the list. The colour target is then
 * blitted into the GUI layer the state belongs to.</p>
 *
 * <p>The engine calls {@link #prepare} once per state per frame. Depth is cleared to 0 — 26.3 renders with
 * reversed-Z, so 0 is the far plane and "everything is still drawable".</p>
 */
public class BBSGuiRenderer extends PictureInPictureRenderer<BBSGuiRenderState>
{
    private static final double CLEAR_DEPTH = 0D;
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("BBS");

    private GpuTexture colorTexture;
    private GpuTextureView colorView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private int width = -1;
    private int height = -1;

    @Override
    public Class<BBSGuiRenderState> getRenderStateClass()
    {
        return BBSGuiRenderState.class;
    }

    @Override
    protected String getTextureLabel()
    {
        return "bbs_gui_render_state";
    }

    @Override
    public void prepare(BBSGuiRenderState state, GuiRenderState guiRenderState, FeatureRenderDispatcher dispatcher, int guiScale)
    {
        int w = Math.max(1, (state.x1() - state.x0()) * Math.max(1, guiScale));
        int h = Math.max(1, (state.y1() - state.y0()) * Math.max(1, guiScale));

        if (w != this.width || h != this.height || this.colorView == null)
        {
            this.resize(w, h);
        }

        if (this.colorView == null)
        {
            return;
        }

        Matrix4fStack stack = RenderSystem.getModelViewStack();

        stack.pushMatrix();

        try
        {
            /* The recorded meshes already carry their own model-view in their vertices (see
             * BBSRenderContext.capture), so the global one has to be identity. */
            stack.identity();

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

            BBSRenderContext.render(state.meshes(), encoder, this.colorView, this.depthView);
        }
        catch (RuntimeException e)
        {
            /* A broken draw list must not take the whole GUI pass with it; the blit below still runs so the
             * panel keeps its last valid image instead of flashing the cleared target. */
            LOGGER.error("BBS GUI render state failed", e);
        }
        finally
        {
            stack.popMatrix();
        }

        guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(this.colorView, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
            new Matrix3x2f(state.pose()),
            state.x0(), state.y0(), state.x1(), state.y1(),
            0F, 1F, 1F, 0F,
            state.color(),
            state.scissorArea()
        ));
    }

    /**
     * Not used: {@link #prepare} replays the BBS draw list itself instead of collecting vanilla submit
     * nodes. The abstract contract still requires the method.
     */
    @Override
    protected void renderToTexture(BBSGuiRenderState state, PoseStack stack, SubmitNodeCollector collector)
    {}

    private void resize(int w, int h)
    {
        this.closeTargets();

        GpuDevice device = RenderSystem.getDevice();

        this.colorTexture = device.createTexture(() -> "BBS GUI render state", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        this.colorView = device.createTextureView(this.colorTexture);
        this.depthTexture = device.createTexture(() -> "BBS GUI render state depth", GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, w, h, 1, 1);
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
        this.closeTargets();

        super.close();
    }
}
