package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.utils.pose.Pose;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Per-submit mob pose payload, carried on the {@link EntityRenderState} of the form's own draw.
 *
 * <p>Since 26.3 a renderer only submits its model; the model is animated and drawn later, by
 * {@code ModelFeatureRenderer}, possibly after several other entities were submitted. A static
 * "current form" field is therefore wrong — the draw of one mob form would see another form's
 * pose (or nothing at all). The state object is the only thing that travels from submit to draw,
 * so the rig and the merged pose ride on it through Fabric's {@code RenderStateDataKey}; nested
 * mob forms each own their state and cannot overwrite each other.</p>
 *
 * <p>The draw hook installs the state's context on the render thread for the duration of one
 * {@code renderToBuffer} call. The {@code #current()} stack exists for the mixins inside the model
 * draw ({@code ModelPartMixin}'s pick light, {@code VanillaPose}'s in-flight guard); the state
 * stays the single source of truth.</p>
 */
public final class MobRenderContext
{
    public static final RenderStateDataKey<MobRenderContext> KEY =
        RenderStateDataKey.create(() -> "bbs:mob_render_context");

    private static final ThreadLocal<Deque<MobRenderContext>> ACTIVE = ThreadLocal.withInitial(ArrayDeque::new);

    private final MobRig rig;
    private final Pose pose;
    private final Object model;
    private final boolean picking;

    public MobRenderContext(MobRig rig, Pose pose, Object model, boolean picking)
    {
        this.rig = rig;
        this.pose = pose;
        this.model = model;
        this.picking = picking;
    }

    /** Stamps the context onto a freshly extracted render state (null clears any previous stamp). */
    public static void attach(EntityRenderState state, MobRenderContext context)
    {
        if (state != null)
        {
            ((FabricRenderState) state).setData(KEY, context);
        }
    }

    /** Reads back what {@link #attach} stored when this render state was submitted. */
    public static MobRenderContext of(EntityRenderState state)
    {
        return state == null ? null : ((FabricRenderState) state).getData(KEY);
    }

    /** Publishes the context for one draw call. ALWAYS pair with {@link #pop()} in a finally. */
    public static void push(MobRenderContext context)
    {
        if (context != null)
        {
            ACTIVE.get().push(context);
        }
    }

    public static void pop()
    {
        Deque<MobRenderContext> stack = ACTIVE.get();

        if (!stack.isEmpty())
        {
            stack.pop();
        }
    }

    /** The mob context whose model is being drawn on this thread right now, if any. */
    public static MobRenderContext current()
    {
        return ACTIVE.get().peek();
    }

    public MobRig getRig()
    {
        return this.rig;
    }

    public Pose getPose()
    {
        return this.pose;
    }

    /** True when the model about to be drawn is the one this context was created for. */
    public boolean matches(Object model)
    {
        return this.model != null && this.model == model;
    }

    public boolean isPicking()
    {
        return this.picking;
    }

    /**
     * What to put in the light channel of a part being drawn into the pick buffer. The picker
     * shader reads it as an OFFSET from the form's own id ({@code Target + texCoord2.x}), so 0 is
     * the form itself and a bone is its position in {@link MobRig#ordered()} plus one - the same
     * order {@code MobFormRenderer.updateStencilMap} registers names in.
     *
     * <p>A part that is not in the rig - armor, an elytra, a held item - keeps 0 and picks as the
     * whole form. When the pass is not incrementing (the Alt sweep) this stays 0 as well, because
     * every entity shares one flat id there and a per-bone offset would land on a neighbour.</p>
     */
    public int partLight(ModelPart part)
    {
        if (this.rig == null || !this.picking)
        {
            return 0;
        }

        int index = this.rig.index(part);

        return index < 0 ? 0 : index + 1;
    }
}
