package mchorse.bbs_mod.client.render.special;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.HashMap;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.graphics.ModelPreviewRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import mchorse.bbs_mod.client.renderer.ImmediateBufferSource;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import com.mojang.blaze3d.platform.Lighting;
import org.joml.Matrix4f;

import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.WeakHashMap;
import java.util.Map;

/**
 * Renders BBS form thumbnails (model/billboard/extruded/block/particle) into off-screen FBOs and composites them into form-list cells via the
 * vanilla special-element pipeline. Registered into the otherwise-closed special-element registry by
 * {@code GuiRendererMixin}. This is the mechanism vanilla uses for entity/item 3D-in-GUI thumbnails, adopted
 * here because the form list draws each cell in the GUI record phase where a direct immediate 3D draw cannot
 * composite (two-phase GUI).
 *
 * <p><b>Why we override {@code render(T, GuiRenderState, int)} instead of just {@code render(T, PoseStack)}:</b>
 * the base {@link PictureInPictureRenderer} keeps a SINGLE off-screen texture per renderer instance and its
 * composite quads sample it lazily in the deferred GUI. Vanilla only ever submits one element per renderer
 * type per frame (one inventory player, one loom result…), so that single texture is fine. A LIST submits N
 * thumbnails through this one renderer; with the base's single FBO every deferred quad would sample the
 * last-rendered model. So we keep a per-form texture pool: each cell renders into its own persistent texture
 * and its composite quad samples that — otherwise the framing/draw mirrors the base exactly.</p>
 */
public class BbsFormGuiElementRenderer extends PictureInPictureRenderer<BbsFormGuiElementRenderState>
{
    /* TODO(strip): throttled diagnostic so a failing renderUIPreview is visible in the log instead of silent. */
    private static int errorLog;

    /* 2.7: new ProjectionMatrix2("PIP - bbs form", -1000, 1000, true) + set(w,h)。
     * 26.3 无 ProjectionMatrix2；改用 joml 正交矩阵，y 轴翻转（bottom=h, top=0）等价于 invertY=true。 */
    private final Matrix4f projection = new Matrix4f();
    private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("BBS form preview projection");

    /* ------------------------------------------------------------------------------------------
     * WHY THIS POOL MUST NOT BE REPLACED BY THE BASE CLASS'S SINGLE FBO (conclusion, not style)
     * ------------------------------------------------------------------------------------------
     * PictureInPictureRenderer keeps exactly ONE off-screen colour/depth texture per renderer
     * INSTANCE, and its composite quad samples that texture lazily in the deferred GUI draw.
     * Vanilla is safe with that because it submits at most one element per renderer type per frame
     * (one inventory player, one loom result). The BBS form LIST submits N thumbnails through a
     * SINGLE renderer instance, so a shared texture makes every deferred quad in the list sample
     * whichever model was rendered LAST -> the whole list shows the same thumbnail. That is a
     * functional regression, not an optimisation opportunity. Do not "simplify" this into
     * this.texture / blitTexture(): it compiles, it looks cleaner, and it breaks the list.
     * The only base-compatible alternative is one renderer per form, which is impossible because
     * GuiRenderer's List<PictureInPictureRenderer<?>> is frozen at startup.
     * ------------------------------------------------------------------------------------------ */

    /* Per-form (and per-size) persistent off-screen targets. Keyed by renderer identity + dimensions so the
     * same form shown at two sizes (e.g. toolbar 40x40 and grid 60x80) doesn't thrash one texture. The deferred
     * composite quads sample these, so they MUST survive until the GUI is drawn — hence a persistent pool, not
     * the base's single reused texture. TODO: LRU eviction; currently a bounded leak (forms x sizes shown). */
    private final Map<String, Target> targets = new HashMap<>();

    /* Custom diffuse-light UBO holding the EXACT directions the original setupLevelDiffuseLighting used for UI
     * form previews (FormRenderer.renderUI lightA/lightB). Built lazily once and bound via the public
     * RenderSystem.setShaderLights for a 1:1 match — see lights(). */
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

    
    public void render(BbsFormGuiElementRenderState state, GuiRenderState guiState, int windowScaleFactor)
    {
        int w = (state.x2() - state.x1()) * windowScaleFactor;
        int h = (state.y2() - state.y1()) * windowScaleFactor;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        Target target = this.acquire(state.renderer(), w, h);

        /* TODO(26.3): RenderSystem.outputColorTextureOverride = target.colorView; */
        /* TODO(26.3): RenderSystem.outputDepthTextureOverride = target.depthView; */
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.color, new org.joml.Vector4f(0F, 0F, 0F, 0F), target.depth, 1.0);
        this.projection.identity().setOrtho(0F, (float) w, (float) h, 0F, -1000.0F, 1000.0F, false);
        RenderSystem.setProjectionMatrix(this.projectionBuffer.getBuffer(this.projection), ProjectionType.ORTHOGRAPHIC);

        PoseStack matrices = new PoseStack();

        matrices.translate(w / 2.0F, this.getYOffset(h, windowScaleFactor), 0.0F);

        float f = windowScaleFactor * state.scale();

        matrices.scale(f, f, -f);

        this.renderToTexture(state, matrices, null);
        /* TODO(26.3): this.vertexConsumers.draw(); */

        /* TODO(26.3): RenderSystem.outputColorTextureOverride = null; */
        /* TODO(26.3): RenderSystem.outputDepthTextureOverride = null; */

        /* Composite THIS form's texture into the cell (V-flipped 0,1,1,0 + premultiplied alpha, exactly like
         * the base's renderElement). The pose carries the list's scroll translate. addBlitToCurrentLayer
         * adds directly to the current layer. */
        guiState.addBlitToCurrentLayer(new BlitRenderState(
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(target.colorView, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
            state.pose(),
            state.x1(), state.y1(), state.x2(), state.y2(),
            0.0F, 1.0F, 1.0F, 0.0F,
            -1,
            state.scissorArea()));
    }

    
    protected void renderToTexture(BbsFormGuiElementRenderState state, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector)
    {
        /* 1:1 with the original: bind the same two diffuse-light directions setupLevelDiffuseLighting used,
         * NOT the vanilla ENTITY_IN_UI (inventory) preset which lights from below. Snapshot + restore: the
         * same leak class as ModelPreviewRenderer's — whatever draws after this cell in the prepare pass
         * must not inherit the thumbnail profile. */
        com.mojang.renderpearl.api.buffers.GpuBufferSlice previousLights = RenderSystem.getShaderLights();

        RenderSystem.setShaderLights(this.lights());

        boolean prevActive = ModelPreviewRenderer.ACTIVE;

        ModelPreviewRenderer.ACTIVE = true;

        try
        {
            state.renderer().renderUIPreview(matrices, state.angle(), state.transition(),
                state.x1(), state.y1(), state.x2(), state.y2());
        }
        catch (Exception e)
        {
            /* A single bad form preview must not abort the GUI prepare pass / the other list cells. */
            if (errorLog++ % 120 == 0)
            {
                System.out.println("[BBS list preview] renderUIPreview failed: " + e);
            }
        }
        finally
        {
            ModelPreviewRenderer.TEXTURE = null;
            ModelPreviewRenderer.ACTIVE = prevActive;

            if (previousLights != null)
            {
                RenderSystem.setShaderLights(previousLights);
            }
        }
    }

    /**
     * The two diffuse-light directions the original {@code FormRenderer.renderUI} fed to
     * {@code RenderSystem.setupLevelDiffuseLighting} (lightA/lightB), as a one-slice Lighting UBO. The 1.21.5
     * Lighting UBO is exactly two std140 vec3s and the vanilla {@code DiffuseLighting.Type} is only a slice
     * index ({@code DiffuseLighting.updateBuffer} writes just the two vectors), so we build our own buffer and
     * bind it through the public {@code RenderSystem.setShaderLights(GpuBufferSlice)} — an exact reproduction.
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

    private Target acquire(FormRenderer<?> key, int w, int h)
    {
        String id = System.identityHashCode(key) + "_" + w + "x" + h;
        Target target = this.targets.get(id);

        if (target != null)
        {
            return target;
        }

        GpuDevice device = RenderSystem.getDevice();

        target = new Target();
        /* usage 12 = RENDER_ATTACHMENT | TEXTURE_BINDING (render target + sampled); depth 8 = RENDER_ATTACHMENT. */
        /* TODO(26.3): target.color = device.createTexture(() -> "BBS form thumbnail", GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1); */
        target.colorView = device.createTextureView(target.color);
        /* TODO(26.3): target.depth = device.createTexture(() -> "BBS form thumbnail depth", GpuTexture.USAGE_RENDER_ATTACHMENT, TextureFormat.DEPTH32, w, h, 1, 1); */
        target.depthView = device.createTextureView(target.depth);

        this.targets.put(id, target);

        return target;
    }

    
    protected float getYOffset(int height, int windowScaleFactor)
    {
        /* Anchor the model ~85% down the cell (feet near the bottom), matching the original getUIMatrix
         * vertical placement (y1 + 0.85*(y2-y1)). */
        return 0.85F * height;
    }

    
    protected String getName()
    {
        return "bbs form";
    }

    
    public void close()
    {
        /* TODO(26.3): super.close(); */

        for (Target target : this.targets.values())
        {
            target.colorView.close();
            target.color.close();
            target.depthView.close();
            target.depth.close();
        }

        this.targets.clear();
        this.projectionBuffer.close();
        /* TODO(26.3): this.projection.close(); */

        if (this.lightsBuffer != null)
        {
            this.lightsBuffer.close();
            this.lightsBuffer = null;
            this.lights = null;
        }
    }

    private static final class Target
    {
        private GpuTexture color;
        private GpuTextureView colorView;
        private GpuTexture depth;
        private GpuTextureView depthView;
    }
}
