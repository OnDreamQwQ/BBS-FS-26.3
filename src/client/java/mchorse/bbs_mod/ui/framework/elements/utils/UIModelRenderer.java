package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.report.Report;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.entity.monster.breeze.Slide;
import net.minecraft.world.level.levelgen.structure.templatesystem.rule.blockentity.Clear;

import com.mojang.renderpearl.api.GpuFormat;

import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.InverseView;
import mchorse.bbs_mod.graphics.ModelPreviewRenderer;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderState;
import mchorse.bbs_mod.client.BBSRendering;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.camera.Camera;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Set;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.OrbitCamera;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.platform.Lighting;
import mchorse.bbs_mod.client.renderer.Tesselator;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Intersectiond;
import org.joml.Matrix3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;

import net.minecraft.client.model.Model;
/**
 * Model renderer GUI element
 *
 * This base class can be used for full screen model viewer.
 *
 * <p>It is flown the way the film's orbit is flown, and for the same reason the two exist at
 * all: the left button swings the view around what is being looked at, the middle one (or Shift
 * with the left) slides it along the plane of the screen, the wheel closes in by a share of the
 * distance rather than by a fixed step, and what is drawn chases where the input has put it
 * instead of snapping there. Everything one learns in the film viewport is worth the same in a
 * preview.</p>
 */
public abstract class UIModelRenderer extends UIElement
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static Vector3d vec = new Vector3d();
    private static Matrix3d mat = new Matrix3d();

    /** As far as the view may be tipped: straight up and down is where the maths gives out. */
    private static final float PITCH_LIMIT = MathUtils.PI * 0.5F - 0.01F;

    private static final float MIN_DISTANCE = 0.5F;
    private static final float MAX_DISTANCE = 256F;

    /** How much of the distance one notch of the wheel eats; Ctrl takes a bigger bite. */
    private static final float ZOOM_STEP = 0.1F;
    private static final float ZOOM_STEP_FAST = 0.22F;

    protected IEntity entity = new StubEntity();

    protected int timer;
    protected int dragging;

    public Camera camera = new Camera();

    public Vector3f pos = new Vector3f();
    public boolean grid = true;

    /* What the input drives, and - in pos, camera.rotation and distance - what is drawn chasing it */
    private final Vector2f targetRotation = new Vector2f();
    private final Vector3f targetPos = new Vector3f();
    private float distance;
    private float targetDistance;

    private Vector3d cachedPlaneIntersection = new Vector3d();
    private Vector3f cachedPos = new Vector3f();
    private Camera cachedCamera = new Camera();
    private Vector3d plane = new Vector3d();
    private float lastX;
    private float lastY;

    private long tick;
    private Matrix4f transform = new Matrix4f();

    protected int viewportW;
    protected int viewportH;

    /* Editor-preview diffuse lighting (faithful to 1.21.1 commit 0affc6c4): the original called
     * RenderSystem.setupLevelDiffuseLighting(new Vector3f(0, 0.85, -1).normalize(),
     * new Vector3f(0, 0.85, 1).normalize(), this.camera.view) right before renderUserModel. That 3-arg
     * overload was removed in 1.21.5+ (only setShaderLights(GpuBufferSlice) remains; DiffuseLighting's
     * Lighting UBO is two std140 vec3s). So we reproduce it the same way BbsFormGuiElementRenderer.lights()
     * does for the LIST previews: a persistent two-vec3 Lighting UBO bound via RenderSystem.setShaderLights.
     * The buffer is allocated lazily once, but RE-WRITTEN every frame because the original transformed the
     * two directions by the LIVE camera.view (so the light stays world-fixed as the model is orbited). */
    private static final Vector3f LIGHT_A = new Vector3f(0F, 0.85F, -1F).normalize();
    private static final Vector3f LIGHT_B = new Vector3f(0F, 0.85F, 1F).normalize();

    private GpuBuffer lightsBuffer;
    private GpuBufferSlice lights;
    private final Vector3f lightDirA = new Vector3f();
    private final Vector3f lightDirB = new Vector3f();

    public UIModelRenderer()
    {
        super();

        this.reset();
    }

    public void setTransform(Matrix4f transform)
    {
        this.transform = transform;
    }

    /**
     * The orthonormal axes of the frame the preview is actually drawn in &mdash;
     * what {@link TransformSpace#GLOBAL}
     * means for anything rendered here. {@link #transform} is multiplied onto the
     * stack before the model AND before the grid ({@link #renderModel}), so it is
     * that frame, not the camera's, that reads as "the world" to the user: the
     * floor grid turns with it. Identity in a plain preview, so GLOBAL stays the
     * flat scene axes there; the model block's immersive editing sets it to the
     * BLOCK's own transform, and then GLOBAL follows the block the way the film's
     * follows the replay. Scale is divided out &mdash; these are directions, and
     * a scaled block must not stretch the gizmo's frame.
     */
    public Matrix3f getSceneAxes()
    {
        return MatrixStackUtils.stripScale(this.transform).get3x3(new Matrix3f());
    }

    /**
     * Lift a matrix out of the previewed form's own frame into the frame the
     * preview is drawn in &mdash; i.e. apply {@link #transform}, exactly as
     * {@link #renderModel} does before the model reaches the stack.
     *
     * <p>The gizmo needs this because its two halves are recovered from
     * different places: the drawn origin and axes come back out of the RENDER
     * matrix (so they already carry the transform), while the drag's Jacobian
     * and rotation axes are SAMPLED from the editor's own bone matrices (which
     * do not). With a plain preview the transform is the identity and the two
     * agree by accident; inside a rotated model block they would disagree by
     * the block's rotation, and every drag would run off the handles. Scale is
     * deliberately kept &mdash; a Jacobian must map local units to the scene's
     * real distances.
     */
    public Matrix4f toSceneMatrix(Matrix4f matrix)
    {
        return new Matrix4f(this.transform).mul(matrix);
    }

    public void setRotation(float yaw, float pitch)
    {
        this.targetRotation.set(MathUtils.clamp(MathUtils.toRad(pitch), -PITCH_LIMIT, PITCH_LIMIT), MathUtils.toRad(yaw));
        this.camera.rotation.x = this.targetRotation.x;
        this.camera.rotation.y = this.targetRotation.y;
    }

    public void setPosition(float x, float y, float z)
    {
        this.pos.set(x, y, z);
        this.targetPos.set(x, y, z);
    }

    /** Slide the view onto a point, letting the smoothing carry it there. */
    public void focus(float x, float y, float z)
    {
        this.targetPos.set(x, y, z);
    }

    public void setDistance(float distance)
    {
        this.distance = MathUtils.clamp(distance, MIN_DISTANCE, MAX_DISTANCE);
        this.targetDistance = this.distance;
    }

    public IEntity getEntity()
    {
        return this.entity;
    }

    public void reset()
    {
        this.setDistance(2.25F);
        this.setPosition(0, 1, 0);
        this.setRotation(0, 0);
    }

    public boolean isDragging()
    {
        return this.dragging != 0;
    }

    public boolean isDraggingPosition()
    {
        return this.dragging == 2;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.isDragging() && this.area.isInside(context) && (context.mouseButton == 0 || context.mouseButton == 2))
        {
            this.dragging = Window.isShiftPressed() || context.mouseButton == 2 ? 2 : 1;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            this.cachedPos.set(this.targetPos);
            this.cachedCamera.copy(this.camera);
            this.plane.set(0, 0, 1);
            this.rotateVector(this.plane);

            this.cachedPlaneIntersection = this.calculateOnPlane(context);
        }

        return false;
    }

    /** The wheel closes in by a share of the distance, so it is as fine up close as it is far out. */
    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && !this.isDragging() && context.mouseWheel != 0)
        {
            float step = Window.isCtrlPressed() ? ZOOM_STEP_FAST : ZOOM_STEP;
            float factor = (float) Math.pow(1F - step, context.mouseWheel);

            this.targetDistance = MathUtils.clamp(this.targetDistance * factor, MIN_DISTANCE, MAX_DISTANCE);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.dragging = 0;

        return super.subMouseReleased(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.updateLogic(context);

        context.batcher.clip(this.area, context);
        this.renderModel(context);
        context.batcher.unclip(context);

        super.render(context);
    }

    /**
     * What is drawn walks towards what the input has set, by the share of the way a frame is
     * worth. With the smoothing turned off it simply is what the input set.
     */
    private void applySmoothing()
    {
        float smoothness = BBSSettings.editorCameraSmoothness.get();

        if (smoothness <= 0F)
        {
            this.camera.rotation.x = this.targetRotation.x;
            this.camera.rotation.y = this.targetRotation.y;
            this.pos.set(this.targetPos);
            this.distance = this.targetDistance;

            return;
        }

        float dt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaTicks();
        float factor = 0F;

        this.camera.rotation.x = Lerps.lerp(this.camera.rotation.x, this.targetRotation.x, factor);
        this.camera.rotation.y = Lerps.lerp(this.camera.rotation.y, this.targetRotation.y, factor);
        this.pos.lerp(this.targetPos, factor);
        this.distance = Lerps.lerp(this.distance, this.targetDistance, factor);
    }

    private void updateLogic(UIContext context)
    {
        this.applySmoothing();

        long tick = context.getTick();
        long i = tick - this.tick;

        if (i > 10)
        {
            i = 10;
        }

        while (i > 0)
        {
            this.update();
            i --;
        }

        this.tick = tick;
    }

    /**
     * Update logic
     */
    protected void update()
    {
        this.timer += 1;
        this.entity.setAge(this.timer);
    }

    /**
     * Collect this element's model into the engine's picture-in-picture pass.
     *
     * <p>Called from {@link ModelPreviewPipRenderer#renderToTexture} while the engine's own render pass is
     * open, with the collector it prepared. This is the BBS2 2.3.1 split: {@link #renderModel} only
     * <i>records</i> the preview during the UI phase, and every draw happens here, inside a pass that
     * belongs to the engine. The old path did the same work from the client tick and then handed the nodes
     * to a shared {@code FeatureRenderDispatcher} frame; failing there left the encoder thinking a pass was
     * still open, and the next glyph bake died with "Close the existing render pass". Nothing here can do
     * that — the collector is a plain node list, and the only pass involved is opened and closed by
     * {@code prepare}.</p>
     *
     * <p>The four preview globals are pushed like brackets, not switched on: a nested preview (a form
     * palette inside a model editor, a thumbnail inside a panel) inherits whatever the outer one set, and
     * restoring the previous values on the way out is what keeps two previews in one frame from eating each
     * other's texture key.</p>
     */
    public void renderModelToPip(ModelPreviewRenderState state, SubmitNodeCollector collector)
    {
        UIContext context = state.context();

        boolean previousActive = ModelPreviewRenderer.ACTIVE;
        net.minecraft.resources.Identifier previousTexture = ModelPreviewRenderer.TEXTURE;
        SubmitNodeCollector previousCollector = ModelPreviewRenderer.COLLECTOR;
        Matrix4f previousProjection = ModelPreviewRenderer.PROJECTION;
        SubmitNodeCollector previousFallback = FormRenderingContext.collectorFallback;
        SubmitNodeCollector previousQueue = QueueDispatch.pushQueue(collector);
        boolean worldFormsWere = BBSRendering.suspendWorldForms();

        ModelPreviewRenderer.ACTIVE = true;
        /* Cleared rather than inherited: ModelFormRenderer.render3D sets it from the model it is about to
         * draw, and a stale value from the previous preview would key this geometry on that model's
         * texture — an invisible model, with everything else looking right. */
        ModelPreviewRenderer.TEXTURE = null;
        ModelPreviewRenderer.COLLECTOR = collector;
        /* The gizmo lens reads the projection it is drawn through; give it the same reversed-Z matrix
         * ModelPreviewPipRenderer uploaded, or it draws itself through the world's frame. */
        ModelPreviewRenderer.PROJECTION = new Matrix4f().m22(-0.5F).m32(0.5F).mul(this.camera.projection);
        FormRenderingContext.collectorFallback = collector;

        InverseView.set(new Matrix3f(this.camera.view).invert());

        try
        {
            /* Grid first, model second: the grid is depth-tested, so the model occludes the lines behind
             * it — the 1.21.1 ordering. Both reach the collector through QueueDispatch, which is why it is
             * pushed before either of them runs. */
            if (this.grid)
            {
                this.renderGrid(context);
            }

            this.renderUserModel(context);
        }
        catch (Exception e)
        {
            /* The model may already be queued; what a throw really costs is everything after it (the
             * editor's gizmo and its pick stencil). Swallowing it blind is what made "the gizmo does not
             * render" impossible to diagnose, so report each distinct failure once. */
            reportPreviewFailure(e);
        }
        finally
        {
            BBSRendering.restoreWorldForms(worldFormsWere);
            QueueDispatch.popQueue(previousQueue);
            FormRenderingContext.collectorFallback = previousFallback;
            ModelPreviewRenderer.PROJECTION = previousProjection;
            ModelPreviewRenderer.COLLECTOR = previousCollector;
            ModelPreviewRenderer.TEXTURE = previousTexture;
            ModelPreviewRenderer.ACTIVE = previousActive;
        }
    }

    /** Distinct preview failures already reported, so a per-frame throw logs once instead of every frame. */
    private static final Set<String> reportedPreviewFailures = new HashSet<>();

    /**
     * Log a swallowed preview-pass failure the first time each distinct one is seen. The editor keeps
     * running (the model still blits), but the overlays that were queued behind the failure are gone,
     * so this must not stay invisible.
     */
    private static void reportPreviewFailure(Exception e)
    {
        StackTraceElement[] trace = e.getStackTrace();
        String key = e.getClass().getName() + ":" + e.getMessage()
            + (trace.length > 0 ? "@" + trace[0] : "");

        if (reportedPreviewFailures.add(key))
        {
            LOGGER.error("[BBS preview] model preview pass failed — the gizmo visual and its pick "
                + "stencil were dropped for this frame", e);
        }
    }

    /**
     * GUI phase: describe this panel's 3D preview to the renderer, then process viewport input.
     *
     * <p>Nothing is drawn here — that is the whole difference from the old path. The camera is set up now
     * (the projection must describe the panel's aspect, and the orbit input has already been applied this
     * frame), and the rect plus the current scissor go into {@code GuiRenderState}. The engine's
     * picture-in-picture phase picks the state up later in the same frame, hands it to
     * {@link ModelPreviewPipRenderer#prepare}, and composites the result where this rect was recorded.</p>
     */
    private void renderModel(UIContext context)
    {
        if (this.area.w > 0 && this.area.h > 0)
        {
            this.setupPosition();
            this.setupViewport(context);

            /* Flush the element's own quad batch first, so the preview composites at the point in the
             * layer order where it was recorded instead of after whatever chrome is still pending in the
             * batcher — the same order the form-list thumbnails use. */
            context.batcher.flush();

            GuiGraphicsExtractor dc = context.batcher.getContext();

            /* 26.3 cannot execute a BBS pipeline from the engine's collector (see
             * ModelPreviewRenderer#isEngineLayer), so the panel stops submitting geometry to the engine
             * and BBS replays it itself: the geometry is recorded into BBSRenderContext here, carried in
             * BBSGuiRenderState, and drawn by BBSGuiRenderer's own pass. Same split as BBS2 2.3.1. */
            Matrix4f projection = new Matrix4f().m22(-0.5F).m32(0.5F).mul(this.camera.projection);

            try (BBSRenderContext render = new BBSRenderContext(projection, new Matrix4f(), BBS_GUI_COLOR_FORMAT, true))
            {
                render.setInverseViewRotation(new Matrix3f(this.camera.view).invert());

                /* The legacy bracket is kept as the "this is an in-panel preview" marker: the cubic
                 * builders read ModelPreviewRenderer.ACTIVE to pick their preview exit, and TEXTURE is
                 * filled in by the model form renderer while it walks the bones. Only the collector is
                 * gone — geometry now lands in this context. Restored in a finally so an exception in the
                 * walk can never leak ACTIVE into the world phase. */
                var previousActive = ModelPreviewRenderer.ACTIVE;
                var previousTexture = ModelPreviewRenderer.TEXTURE;

                ModelPreviewRenderer.ACTIVE = true;
                ModelPreviewRenderer.TEXTURE = null;

                try
                {
                    /* Grid first, model second: the grid is depth-tested, so the model occludes the
                     * lines behind it — the 1.21.1 ordering. */
                    if (this.grid)
                    {
                        this.renderGrid(context);
                    }

                    this.renderUserModel(context);
                }
                finally
                {
                    ModelPreviewRenderer.TEXTURE = previousTexture;
                    ModelPreviewRenderer.ACTIVE = previousActive;
                }

                dc.guiRenderState.addPicturesInPictureState(new BBSGuiRenderState(
                    render.snapshot(),
                    context.globalX(this.area.x), context.globalY(this.area.y),
                    context.globalX(this.area.x + this.area.w), context.globalY(this.area.y + this.area.h),
                    dc.scissorStack.peek()));
            }
        }

        this.processInputs(context);
    }

    /**
     * Colour format of the target {@link mchorse.bbs_mod.graphics.gui.BBSGuiRenderer} replays into: it
     * creates its picture-in-picture colour attachment as {@code RGBA8_UNORM}, so every mesh recorded
     * here has to be compiled for that format or its pipeline does not match the pass.
     */
    private static final GpuFormat BBS_GUI_COLOR_FORMAT = GpuFormat.RGBA8_UNORM;

    /**
     * Build the per-vertex {@link PoseStack} pre-loaded with the camera model-view
     * ({@code camera.view (rotation) * translate(-position) * transform}). The cubic geometry
     * (CubicCubeRenderer) transforms its model-space vertices by this stack, so positions end up in
     * VIEW space; {@link ModelPreviewRenderer#begin} keeps the global model-view identity and supplies
     * only the perspective projection. This matches vanilla world entity rendering (camera baked into the
     * per-vertex position matrix, ModelViewMat ~identity) and the old 1.21.1 BBS recipe. Subclasses must
     * use this for the {@code FormRenderingContext} stack instead of a fresh identity {@code PoseStack}.
     */
    protected PoseStack createCameraStack()
    {
        PoseStack stack = new PoseStack();

        MatrixStackUtils.scale(stack, this.camera.view);
        stack.translate(-this.camera.position.x, -this.camera.position.y, -this.camera.position.z);
        MatrixStackUtils.scale(stack, this.transform);

        return stack;
    }

    /**
     * The editor-preview Lighting UBO, re-uploaded each frame with the two {@link #LIGHT_A}/{@link #LIGHT_B}
     * directions transformed by the LIVE {@code camera.view} (direction-only). This reproduces the original
     * {@code RenderSystem.setupLevelDiffuseLighting(LIGHT_A, LIGHT_B, camera.view)} of commit 0affc6c4 with the
     * 1.21.11 API: vanilla's Lighting UBO is exactly two std140 vec3s ({@link DiffuseLighting#UBO_SIZE}) and the
     * only public binder left is {@link RenderSystem#setShaderLights(GpuBufferSlice)} — see the in-tree LIST-preview
     * twin {@code BbsFormGuiElementRenderer.lights()}. The {@link GpuBuffer} is allocated lazily once (no per-frame
     * allocation); only its contents are rewritten, because the directions depend on the per-frame camera view.
     */
    private GpuBufferSlice editorLights()
    {
        /* Bind the light directions RAW (fixed/world space), NOT transformed by camera.view: at runtime the
         * camera.view-transformed variant lit the model from the wrong angle. The in-tree LIST-preview twin
         * (BbsFormGuiElementRenderer.lights()) likewise binds its directions untransformed, so lit normals here
         * are evaluated against the same fixed light the thumbnails use, independent of orbit. */
        this.lightDirA.set(LIGHT_A);
        this.lightDirB.set(LIGHT_B);

        try (MemoryStack stack = MemoryStack.stackPush())
        {
            ByteBuffer data = Std140Builder.onStack(stack, Lighting.UBO_SIZE)
                .putVec3(this.lightDirA)
                .putVec3(this.lightDirB)
                .get();

            if (this.lightsBuffer == null)
            {
                /* usage 136 = UNIFORM | COPY_DST, mirroring DiffuseLighting's own Lighting UBO and the
                 * in-tree BbsFormGuiElementRenderer.lights() buffer. */
                this.lightsBuffer = RenderSystem.getDevice().createBuffer(() -> "BBS editor preview lights UBO", 136, data);
                this.lights = this.lightsBuffer.slice(0, Lighting.UBO_SIZE);
            }
            else
            {
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.lights, data);
            }
        }

        return this.lights;
    }

    protected void processInputs(UIContext context)
    {
        int mouseX = context.mouseX;
        int mouseY = context.mouseY;

        if (this.isDragging())
        {
            if (this.isDraggingPosition())
            {
                if (this.lastX != context.mouseX || this.lastY != context.mouseY)
                {
                    Vector3d newPoint = this.calculateOnPlane(context);

                    this.targetPos.set(this.cachedPos);
                    this.targetPos.sub((float) newPoint.x, (float) newPoint.y, (float) newPoint.z);
                    this.targetPos.add((float) this.cachedPlaneIntersection.x, (float) this.cachedPlaneIntersection.y, (float) this.cachedPlaneIntersection.z);

                    this.lastX = mouseX;
                    this.lastY = mouseY;
                }
            }
            else
            {
                float angle = OrbitCamera.dragAngleSpeed() * 4F;

                this.targetRotation.y += (mouseX - this.lastX) * angle;
                this.targetRotation.x = MathUtils.clamp(this.targetRotation.x + (mouseY - this.lastY) * angle, -PITCH_LIMIT, PITCH_LIMIT);

                this.lastX = mouseX;
                this.lastY = mouseY;
            }
        }
    }

    public void setupPosition()
    {
        this.camera.position.set(this.pos);

        vec.set(0, 0, -this.distance);
        this.rotateVector(vec);

        this.camera.position.x += vec.x;
        this.camera.position.y += vec.y;
        this.camera.position.z += vec.z;
    }

    private Vector3d calculateOnPlane(UIContext context)
    {
        Vector3d vector = new Vector3d();
        Vector3d origin = new Vector3d(this.cachedCamera.position).sub(this.cachedPos);
        Vector3d destination = new Vector3d(this.cachedCamera.getMouseDirection(context.mouseX, context.mouseY, this.area.x, this.area.y, this.area.w, this.area.h)).mul(this.distance * 2D).add(origin);
        Intersectiond.intersectLineSegmentPlane(origin.x, origin.y, origin.z, destination.x, destination.y, destination.z, this.plane.x, this.plane.y, this.plane.z, 0, vector);

        return vector;
    }

    private void rotateVector(Vector3d vec)
    {
        mat.identity().rotateX(this.camera.rotation.x);
        mat.transform(vec);
        mat.identity().rotateY(MathUtils.PI - this.camera.rotation.y);
        mat.transform(vec);
    }

    protected void setupViewport(UIContext context)
    {
        /* TODO(1.21.11 render): GL11.glClear(GL_DEPTH_BUFFER_BIT) + RenderSystem.viewport(...) disabled.
         * Depth clear and viewport scoping must go through the new framebuffer/RenderPass model; the
         * per-element scissor/viewport rect (vx/vy/vw/vh below) is still computed for when that lands. */
        Minecraft mc = Minecraft.getInstance();

        /* Measure against the REAL window, not the film/video framebuffer. This preview renders in the
         * world phase (BBSRendering.renderingWorld == true); if the film system also has customSize set
         * (an open camera/replay/action editor), Window.getWidth()/getHeight() are mixin-overridden to the
         * VIDEO resolution (canReplaceFramebuffer() == customSize && renderingWorld) — which would size this
         * UI panel's FBO to the video resolution instead of its on-screen pixels. Clear renderingWorld for
         * the measurement so the Window getters report the real screen size (pre-world-phase behaviour). */
        boolean prevRenderingWorld = BBSRendering.renderingWorld;
        BBSRendering.renderingWorld = false;

        int vw;
        int vh;

        try
        {
            float rx = (float) Math.round(mc.getWindow().getWidth() / (double) context.menu.width);
            float ry = (float) Math.round(mc.getWindow().getHeight() / (double) context.menu.height);

            int vx = (int) (this.area.x * rx);
            int vy = (int) (mc.getWindow().getHeight() - (this.area.y + this.area.h) * ry);

            vw = (int) (this.area.w * rx);
            vh = (int) (this.area.h * ry);
        }
        finally
        {
            BBSRendering.renderingWorld = prevRenderingWorld;
        }

        this.viewportW = vw;
        this.viewportH = vh;

        this.camera.updatePerspectiveProjection(vw, vh);
        this.camera.updateView();
    }

    /**
     * Draw your model here
     */
    protected abstract void renderUserModel(UIContext context);

    protected void renderUserModelOverlay(UIContext context)
    {}

    /**
     * Render block of grass under the model (which signify where
     * located the ground below the model)
     *
     * <p>1.21.11 port: faithful to the original 11x11 ground grid (coloured Z/X centre axes blue/red, the rest
     * grey). Two forced deviations from the 1.21.1 code: (1) the 3D position matrix is taken from
     * {@link #createCameraStack()} — the same {@code camera.view * translate(-pos) * transform} stack baked
     * into the model vertices — instead of {@code DrawContext.getMatrices()} (now 2D); (2) the flush goes
     * through the BBS POSITION_COLOR DEBUG_LINES pipeline ({@link Draw#flushLines}) since
     * {@code RenderSystem.setShader} + {@code BufferRenderer.drawWithGlobalProgram} were removed in 1.21.5.
     * Called from {@link #renderModelToPip}, i.e. while the picture-in-picture pass is being collected: the
     * perspective projection is the preview's and the global model-view is identity, and the lines leave
     * through {@link Draw#flushLines} → {@code QueueDispatch}, which that method has pointed at the
     * engine's collector.</p>
     */
    protected void renderGrid(UIContext context)
    {
        Matrix4f matrix4f = this.createCameraStack().last().pose();

        BufferBuilder builder = Tesselator.getInstance().begin(PrimitiveTopology.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

        for (int x = 0; x <= 10; x ++)
        {
            if (x == 0)
            {
                builder.addVertex(matrix4f, x - 5, 0, -5).setColor(0F, 0F, 1F, 1F);
                builder.addVertex(matrix4f, x - 5, 0, 5).setColor(0F, 0F, 1F, 1F);
            }
            else
            {
                builder.addVertex(matrix4f, x - 5, 0, -5).setColor(0.25F, 0.25F, 0.25F, 1F);
                builder.addVertex(matrix4f, x - 5, 0, 5).setColor(0.25F, 0.25F, 0.25F, 1F);
            }
        }

        for (int x = 0; x <= 10; x ++)
        {
            if (x == 0)
            {
                builder.addVertex(matrix4f, -5, 0, x - 5).setColor(1F, 0F, 0F, 1F);
                builder.addVertex(matrix4f, 5, 0, x - 5).setColor(1F, 0F, 0F, 1F);
            }
            else
            {
                builder.addVertex(matrix4f, -5, 0, x - 5).setColor(0.25F, 0.25F, 0.25F, 1F);
                builder.addVertex(matrix4f, 5, 0, x - 5).setColor(0.25F, 0.25F, 0.25F, 1F);
            }
        }

        /* Inside the picture-in-picture pass the engine executes our collector, and it can only run its own
         * pipelines (crash 2026-12-10 21:03:56) — so the grid goes out on the engine's line layer there. */
        if (ModelPreviewRenderer.ACTIVE)
        {
            Draw.flushLines(builder, net.minecraft.client.renderer.rendertype.RenderTypes.lines());
        }
        else
        {
            Draw.flushLines(builder);
        }
    }
}
