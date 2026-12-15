package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public class FormRenderingContext
{
    public FormRenderType type;
    public IEntity entity;
    public PoseStack stack;
    public PoseStack world;
    public int light;
    public int overlay;
    public float transition;
    public final Camera camera = new Camera();
    public StencilMap stencilMap;
    public boolean ui;
    public int color;
    /* 26.3 submits model geometry through the frame's node collector, which is not part of the
     * legacy MultiBufferSource path this context was built around. Entity renderers hand it in;
     * null means "no node pipeline here" (UI preview, picking pass), and anything that can only
     * be submitted (armor) then has nowhere to go. */
    /**
     * Collector used by contexts that do not carry one explicitly. The (removed) preview capture bracket
     * installs the queue it is about to flush into its own framebuffer, so an in-panel preview submits
     * through the same path as the world instead of falling into every "no collector -> skip" branch.
     * Those branches are why editor previews stayed blank while the code read as correct.
     */
    public static SubmitNodeCollector collectorFallback;

    public SubmitNodeCollector collector = collectorFallback;
    public boolean modelRenderer;
    public long modelRendererTick;

    public FormRenderingContext()
    {}

    public FormRenderingContext set(FormRenderType type, IEntity entity, PoseStack stack, int light, int overlay, float transition)
    {
        this.type = type == null ? FormRenderType.ENTITY : type;
        this.entity = entity;
        this.stack = stack;

        /* Reused, not reallocated: set() runs per replay per frame, and nothing retains the
         * stack itself (readers snapshot matrices). The drain guards against a render that
         * left it unbalanced. */
        if (this.world == null)
        {
            this.world = new PoseStack();
        }
        else
        {
            while (!this.world.isEmpty())
            {
                this.world.popPose();
            }

            /* 26.3: PoseStack has no loadIdentity(); the loop above already popped every entry,
             * and last() hands out a fresh identity pose on an empty stack. */
        }
        this.light = light;
        this.overlay = overlay;
        this.transition = transition;
        this.stencilMap = null;
        this.ui = false;
        this.color = 0xffffffff;

        if (entity != null && (this.type == FormRenderType.ENTITY || this.type == FormRenderType.MODEL_BLOCK))
        {
            double x = Lerps.lerp(entity.getPrevX(), entity.getX(), transition);
            double y = Lerps.lerp(entity.getPrevY(), entity.getY(), transition);
            double z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition);

            float yBodyRot = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition);

            this.world.translate(x, y, z);
            this.world.rotate(com.mojang.math.Axis.YP.rotationDegrees(-yBodyRot));
        }

        return this;
    }

    public FormRenderingContext camera(Camera camera)
    {
        this.camera.copy(camera);
        this.camera.updateView();

        return this;
    }

    public FormRenderingContext camera(net.minecraft.client.Camera /* NECESSARY */ camera)
    {
        this.camera.position.set(camera.position().x, camera.position().y, camera.position().z);
        this.camera.rotation.set(MathUtils.toRad(-camera.xRot()), MathUtils.toRad(camera.yRot()), 0F);
        this.camera.fov = MathUtils.toRad(Minecraft.getInstance().options.fov().get().floatValue());
        this.camera.view.identity().rotate(camera.rotation());

        return this;
    }

    public FormRenderingContext stencilMap(StencilMap stencilMap)
    {
        this.stencilMap = stencilMap;

        return this;
    }

    public FormRenderingContext inUI()
    {
        this.ui = true;

        return this;
    }

    public FormRenderingContext color(int color)
    {
        this.color = color;

        return this;
    }

    /**
     * Mark this as a {@link mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer}
     * viewport and hand it that viewport's clock.
     *
     * <p>The tick is here because form ticking in an editor is opt-in
     * ({@link mchorse.bbs_mod.ui.forms.editors.utils.UIPickableFormRenderer#updatable()})
     * and off in the plain form editor. Anything that has to keep moving in a
     * preview regardless &mdash; particles, say &mdash; cannot wait to be
     * ticked and has to run off this instead.
     */
    /**
     * The reference's form: no editor clock, so forms keep their own tick source.
     *
     * 26.3 port note: this tree grew {@link #modelRenderer(long)} because the form editor ticks
     * forms itself; the reference file ({@code VorschauModellRenderer}) still calls the no-arg
     * form, so both exist here rather than bending the reference caller.
     */
    public FormRenderingContext modelRenderer()
    {
        this.modelRenderer = true;

        return this;
    }
    public FormRenderingContext modelRenderer(long tick)
    {
        this.modelRenderer = true;
        this.modelRendererTick = tick;

        return this;
    }

    /**
     * The one render in flight on the render thread, published by
     * {@link mchorse.bbs_mod.forms.FormUtilsClient#render(Form, FormRenderingContext)}.
     *
     * <p>Armor is drawn from inside a model's bone loop, several call levels below the entity
     * renderer that owns the collector. Threading it down would have changed half a dozen
     * signatures for one leaf; a frame-scoped static on the render thread is the same trade the
     * legacy {@code FormUtilsClient#getProvider()} already makes.
     */
    public static FormRenderingContext current;

    public FormRenderingContext collector(SubmitNodeCollector collector)
    {
        this.collector = collector;

        return this;
    }

    public float getTransition()
    {
        return this.transition;
    }

    public boolean isPicking()
    {
        return this.stencilMap != null;
    }

    public int getPickingIndex()
    {
        return this.stencilMap == null ? -1 : this.stencilMap.objectIndex;
    }
}
