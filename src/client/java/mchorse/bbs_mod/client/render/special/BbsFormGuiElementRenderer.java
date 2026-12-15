package mchorse.bbs_mod.client.render.special;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.renderer.ImmediateBufferSource;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.graphics.FormFramebuffer;
import mchorse.bbs_mod.graphics.ModelPreviewRenderer;
import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

/**
 * Draws a BBS form thumbnail into a pooled {@link FormFramebuffer} and composites it into the cell with
 * one blit, replacing the base class's single shared texture (BBS 2.3.1's {@code BbsGuiRenderer} shape).
 *
 * <p>The base {@link PictureInPictureRenderer#prepare} is a complete implementation - it owns one texture,
 * its own ortho, the clear and the feature pass - so overriding only {@code renderToTexture} means every
 * cell in the list writes into that one texture. Rendering and blitting happen per state in order, so the
 * list is not wrong today, but nothing in that design guarantees it: the texture is shared state that
 * survives across cells. Here the target comes from {@link mchorse.bbs_mod.graphics.FormFramebufferPool},
 * so a cell owns its pixels and the blit samples exactly the buffer it rendered into, like the reference's
 * own framebuffer pair.</p>
 *
 * <p>The projection, the pose stack and the clear are copied <i>verbatim</i> from the base (ortho
 * {@code -1000..1000} with {@code invertY}, translate to {@code width/2, 0.85*height}, scale
 * {@code guiScale*scale} with a negated Z, clear to transparent at depth 0) because every form renderer in
 * this tree was written against that frame - including the Y flip that {@code invertY} performs and the
 * normal matrix {@code ModelFormRenderer} discusses.</p>
 *
 * <p>An empty cell is drawn empty on purpose: the target is cleared every frame and a cell whose renderer
 * throws skips the blit entirely, so a form with nothing to show - or one that failed - produces a blank
 * cell rather than the previous cell's picture. That is a deliberate change from the base class, which
 * reused one shared texture and could leave the last thumbnail visible in an empty cell. A blank cell here
 * is not "missing"; it is the honest answer.</p>
 */
public class BbsFormGuiElementRenderer extends PictureInPictureRenderer<BbsFormGuiElementRenderState>
{
    /** Fraction of the cell height the model's feet sit at, matching the original UI matrix. */
    private static final float ANCHOR_Y = 0.85F;

    private static final Vector4f CLEAR_COLOR = new Vector4f(0F, 0F, 0F, 0F);

    /** Throttled diagnostic so a failing preview is visible in the log instead of silent. */
    private static int errorLog;

    /* Field instrumentation: the cost of this renderer is one createRenderPass per visible cell, so the
     * number of cells on screen is a real performance number and not a detail. It is logged once a second
     * together with the distinct target sizes, which is what decides whether the pool recycles or churns
     * (see FramebufferPool: idle targets are matched by exact size and trimmed to 8). */
    private static long sampleStart;
    private static int samplePasses;
    private static final java.util.Set<Long> sampleSizes = new java.util.HashSet<>();

    private final Projection projection = new Projection();
    private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("BBS form preview projection");
    private final SubmitNodeStorage storage = new SubmitNodeStorage();

    /* The two diffuse-light directions the original FormRenderer.renderUI fed to
     * setupLevelDiffuseLighting (lightA/lightB), as a one-slice Lighting UBO. */
    private GpuBuffer lightsBuffer;
    private GpuBufferSlice lights;

    public BbsFormGuiElementRenderer(ImmediateBufferSource vertexConsumers)
    {
        super();
    }

    @Override
    protected String getTextureLabel()
    {
        return "bbs_form";
    }

    public Class<BbsFormGuiElementRenderState> getRenderStateClass()
    {
        return BbsFormGuiElementRenderState.class;
    }

    @Override
    public void prepare(BbsFormGuiElementRenderState state, GuiRenderState guiRenderState, FeatureRenderDispatcher dispatcher, int guiScale)
    {
        /* Off-screen cells cost a pass and a pooled target for a picture nobody sees. UIList already stops
         * iterating rows outside its viewport, but a row can be partially visible while its thumbnail cell
         * is not, and other panels clip a submitted cell away entirely - so cull again on the pose-shifted
         * bounds before touching the pool. Nothing is acquired yet at this point, so skipping needs no
         * release. */
        net.minecraft.client.gui.navigation.ScreenRectangle bounds = state.bounds();

        if (bounds == null)
        {
            return;
        }

        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        int guiWidth = minecraft.getWindow().getGuiScaledWidth();
        int guiHeight = minecraft.getWindow().getGuiScaledHeight();

        if (bounds.right() <= 0 || bounds.left() >= guiWidth || bounds.bottom() <= 0 || bounds.top() >= guiHeight)
        {
            return;
        }

        int width = Math.max(1, (state.x1() - state.x0()) * guiScale);
        int height = Math.max(1, (state.y1() - state.y0()) * guiScale);

        /* get(..) returns a Framebuffer by contract; FormFramebufferPool's factory fixes the type. */
        FormFramebuffer target = (FormFramebuffer) BBSModClient.getFramebuffers().getFormFramebuffers().get(width, height);

        GpuBufferSlice previousProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType previousType = RenderSystem.getProjectionType();
        GpuBufferSlice previousLights = RenderSystem.getShaderLights();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();

        boolean rendered = false;

        try
        {
            /* Same frame as the base class, so every renderUIPreview keeps its coordinate meaning. */
            this.projection.setupOrtho(-1000F, 1000F, width, height, true);
            RenderSystem.setProjectionMatrix(this.projectionBuffer.getBuffer(this.projection), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.setShaderLights(this.lights());

            PoseStack poseStack = new PoseStack();

            poseStack.translate(width / 2F, ANCHOR_Y * height, 0F);

            float scale = (float) guiScale * state.scale();

            poseStack.scale(scale, scale, -scale);

            /* Route every submission this cell makes into this renderer's own storage. The forms reach it
             * through two doors - ModelPreviewRenderer.collector() for recorded geometry, and
             * QueueDispatch.queue() for the renderers that submit through the shared dispatcher (mobs,
             * held items, name tags) - so both are redirected for the duration of the call. */
            modelView.pushMatrix();

            boolean previousActive = ModelPreviewRenderer.ACTIVE;
            net.minecraft.client.renderer.SubmitNodeCollector previousCollector = ModelPreviewRenderer.COLLECTOR;
            net.minecraft.client.renderer.SubmitNodeCollector previousQueue = QueueDispatch.pushQueue(this.storage);

            ModelPreviewRenderer.ACTIVE = true;
            ModelPreviewRenderer.COLLECTOR = this.storage;

            try
            {
                state.renderer().renderUIPreview(poseStack, state.angle(), state.transition(), state.x1(), state.y1(), state.x2(), state.y2());

                rendered = true;
            }
            catch (Exception e)
            {
                /* One bad form must not abort the GUI prepare pass or the other cells, and a failed cell
                 * must not blit a half-drawn (or cleared) buffer over its icon. */
                if (errorLog++ % 120 == 0)
                {
                    System.out.println("[BBS form preview] renderUIPreview failed: " + e);
                }
            }
            finally
            {
                QueueDispatch.popQueue(previousQueue);

                ModelPreviewRenderer.COLLECTOR = previousCollector;
                ModelPreviewRenderer.ACTIVE = previousActive;

                modelView.popMatrix();
            }

            if (!rendered)
            {
                return;
            }

            Texture color = target.getMainTexture();
            Texture depth = target.getDepthTexture();

            try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(this.storage);
                 RenderPass pass = target.createRenderPass(RenderSystem.getDevice().createCommandEncoder(),
                     "BBS form preview", Optional.of(CLEAR_COLOR), depth == null ? OptionalDouble.empty() : OptionalDouble.of(0D)))
            {
                RenderSystem.bindDefaultUniforms(pass);
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }

            guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
                RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                TextureSetup.singleTexture(color.getTextureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
                state.pose(), state.x0(), state.y0(), state.x1(), state.y1(),
                0F, 1F, 1F, 0F, -1, state.scissorArea()
            ));

            sample(width, height);
        }
        finally
        {
            BBSModClient.getFramebuffers().getFormFramebuffers().release(target);

            RenderSystem.setProjectionMatrix(previousProjection, previousType);

            if (previousLights != null)
            {
                RenderSystem.setShaderLights(previousLights);
            }
        }
    }

    /**
     * Records one pass and, at most once a second, reports how many passes the renderer ran and how many
     * distinct target sizes were requested. One pass per visible cell is inherent - each cell owns its
     * pixels - so that count is this renderer's whole cost model. The size count says whether
     * {@link mchorse.bbs_mod.graphics.FramebufferPool} recycles or churns: it matches idle targets by
     * exact size and trims them to 8 entries / 128 MB, so a list that shows more distinct cell sizes than
     * that recreates targets every frame instead of reusing them.
     */
    private static void sample(int width, int height)
    {
        long now = System.currentTimeMillis();

        samplePasses += 1;
        sampleSizes.add(((long) width << 32) | (height & 0xFFFFFFFFL));

        if (sampleStart == 0L)
        {
            sampleStart = now;

            return;
        }

        if (now - sampleStart < 1000L)
        {
            return;
        }

        int fps = Math.max(1, net.minecraft.client.Minecraft.getInstance().getFps());

        System.out.println("[BBS form preview] " + samplePasses + " passes/s (~"
            + ((float) samplePasses / fps) + " per frame), " + sampleSizes.size() + " distinct target sizes");

        sampleStart = now;
        samplePasses = 0;
        sampleSizes.clear();
    }

    /**
     * The two diffuse-light directions the original {@code FormRenderer.renderUI} fed to
     * {@code RenderSystem.setupLevelDiffuseLighting} (lightA/lightB), as a one-slice Lighting UBO. The
     * Lighting UBO is exactly two std140 vec3s and the vanilla {@code DiffuseLighting.Type} is only a slice
     * index, so this builds its own buffer and binds it through {@code RenderSystem.setShaderLights}.
     */
    private GpuBufferSlice lights()
    {
        if (this.lights == null)
        {
            Vector3f lightA = new Vector3f(0F, 1F, -0.2F).normalize();
            Vector3f lightB = new Vector3f(-0.85F, 0.85F, 1F).normalize();

            try (MemoryStack stack = MemoryStack.stackPush())
            {
                ByteBuffer data = Std140Builder.onStack(stack, Lighting.UBO_SIZE)
                    .putVec3(lightA)
                    .putVec3(lightB)
                    .get();

                /* usage 136 = UNIFORM | COPY_DST, mirroring DiffuseLighting's own Lighting UBO. */
                this.lightsBuffer = RenderSystem.getDevice().createBuffer(() -> "BBS form preview lights UBO", 136, data);
                this.lights = this.lightsBuffer.slice(0, Lighting.UBO_SIZE);
            }
        }

        return this.lights;
    }

    /**
     * Kept so a subclass, or the record path, cannot re-introduce the base class's frame: this renderer
     * always owns its pass, so the base's {@code renderToTexture} hook is not used.
     */
    @Override
    protected void renderToTexture(BbsFormGuiElementRenderState state, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector)
    {
        throw new UnsupportedOperationException("BbsFormGuiElementRenderer renders in prepare()");
    }

    @Override
    protected float getTranslateY(int height, int windowScaleFactor)
    {
        return ANCHOR_Y * height;
    }


    @Override
    public void close()
    {
        super.close();

        this.projectionBuffer.close();

        if (this.lightsBuffer != null)
        {
            this.lightsBuffer.close();
            this.lightsBuffer = null;
            this.lights = null;
        }
    }
}
