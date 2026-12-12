package mchorse.bbs_mod.forms;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.client.render.MeshReplay;
import mchorse.bbs_mod.utils.GuiSubmitStub;
import net.minecraft.commands.Commands;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.BBSShaders.ModelVariant;
import mchorse.bbs_mod.forms.renderers.utils.FormOverlay;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.rendertype.RenderType;
import mchorse.bbs_mod.client.renderer.Tesselator;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Camera;
import java.util.function.Supplier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import mchorse.bbs_mod.cubic.render.vao.IModelVAO;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.graphics.GehaltenesNetz;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline;
import net.minecraft.client.renderer.texture.OverlayTexture;
import mchorse.bbs_mod.graphics.SofortZeichner;
/**
 * Deferred translucency for forms.
 *
 * <p>Form renderers draw immediately, in entity iteration order, with depth writes on — so a
 * semi-transparent pixel drawn early would occlude anything drawn later behind it. Instead, draws
 * whose texture (or colour) has semi-transparency run twice: an immediate opaque pass (the shader
 * keeps only opaque texels, which write depth), and a command enqueued here. At the end of the
 * frame — after every form has drawn — {@link #flush()} replays the commands sorted far-to-near, so
 * translucent pixels blend over everything without ever hiding it. It is the sort, not the depth
 * mask, that keeps forms behind them visible: solid geometry keeps writing depth in the replay, so a
 * model's own semi-transparent texels still occlude the ones behind them. Only flat forms
 * (billboards, framebuffer screens, label parts) drop the depth write — they have no self-occlusion
 * to preserve.
 *
 * <p>Commands replay finished draw calls with the geometry captured at enqueue time — they never
 * re-run animation, IK or physics.
 *
 * <h2>What the 1.21.11 port changed</h2>
 * The mechanism is the 1.21.1 one; the three things it used to lean on are gone:
 * <ul>
 *   <li>{@code PassMode} was a mutable {@code GlUniform}. It is a compile-time shader define now, so
 *       each pass is a separate {@link ModelVariant} of the model pipeline.</li>
 *   <li>Depth-write and cull were global GL toggles flipped per command inside the flush loop. They
 *       are immutable pipeline state now, so they moved into the variant too and a command carries
 *       nothing but its layer — the flush loop touches no GL state at all.</li>
 *   <li>Retention was a {@code VertexBuffer} uploaded per command. The geometry is kept as a CPU
 *       copy ({@link FormRenderCapture.Captured}, the same one the item path already uses) and
 *       re-emitted into the layer's buffer at flush.</li>
 * </ul>
 */
public class FormTranslucentQueue
{
    public static final int PASS_SINGLE = 0;
    public static final int PASS_OPAQUE = 1;
    public static final int PASS_TRANSLUCENT = 2;

    /* The alpha == 1 split's partition, made on the TEXTURE's alpha instead of the final one — the
     * whole-defer pair for a uniformly faded model (see submit). At form alpha == 1 both partitions
     * are identical, which is what makes the 100% boundary seamless. */
    public static final int PASS_TEX_OPAQUE = 3;
    public static final int PASS_TEX_TRANSLUCENT = 4;

    private static final List<DrawCommand> commands = new ArrayList<>();
    private static boolean active;

    /**
     * Camera-space origin of the form currently being drawn through the buffered vertex consumer path
     * (blocks, items) — its translucent layers can't know their position from the camera-space
     * vertices alone. Non-null also acts as the opt-in for deferring those layers; picking and UI
     * paths never set it.
     */
    private static Vector3f sortOrigin;

    /** Non-null while a group is being recorded: added commands collect here instead of the queue. */
    private static GroupCommand group;

    public static void setSortOrigin(Vector3f origin)
    {
        sortOrigin = origin;
    }

    public static Vector3f getSortOrigin()
    {
        return sortOrigin;
    }

    public static boolean isGroupOpen()
    {
        return group != null;
    }

    /**
     * Start recording a group: until {@link #endGroup()}, added commands collect into one composite
     * command that replays them in insertion order at flush. For forms whose parts depend on each
     * other's depth (a label's text against its background) — the group sorts against other forms as
     * a whole, while its internals keep their original draw order.
     */
    public static void beginGroup(Vector3f cameraSpaceOrigin, boolean cull)
    {
        group = new GroupCommand(cameraSpaceOrigin);
        sortOrigin = new Vector3f(cameraSpaceOrigin);
    }

    public static void endGroup()
    {
        GroupCommand finished = group;

        group = null;
        sortOrigin = null;

        if (finished != null && !finished.children.isEmpty())
        {
            add(finished);
        }
    }

    public static boolean isActive()
    {
        /* The Iris shadow pass re-renders the scene into the shadow map mid-frame: forms there must
         * draw immediately (the shadow map needs their full geometry), and nothing may enqueue — the
         * queue belongs to the main pass. */
        return active && !BBSRendering.isIrisShadowPass();
    }

    /**
     * Whether a draw splits into an immediate opaque pass (writes depth) + a deferred translucent
     * pass. Only when translucency is <em>intrinsic to the texture</em> and the colour is not faded:
     * the solid texels draw now and write depth, the see-through ones defer. A uniform colour fade
     * (alpha &lt; 1) instead takes {@link #needsWholeDefer}, because it drops every texel below the
     * opaque threshold — the split's immediate pass would draw nothing at all, leaving a pointless
     * empty draw call. False outside an active queue scope (UI previews, first-person arm) and during
     * picking (the stencil needs every pixel).
     *
     * <p>Also false when the draws carry a shaderpack's programs ({@link BBSRendering#isIrisWorldForms()}):
     * the split rides the PASS_MODE shader define, which the pack's program knows nothing about — both
     * passes would draw the full texture and every translucent texel would blend twice. Under a pack
     * the draw goes out single-pass and the pack's own pipeline handles its transparency.
     */
    public static boolean needsSplit(StencilMap stencilMap, Texture texture, float alpha)
    {
        return alpha >= 1F && texture != null && texture.hasTranslucency()
            && isActive() && stencilMap == null && !BBSRendering.isIrisWorldForms();
    }

    /**
     * Whether the whole draw defers as one unit with depth writes kept on, sorted between models: a
     * uniform colour fade. The faded model keeps writing depth so it still self-occludes instead of
     * collapsing into an unordered translucent blob, and the transition out of alpha == 1 stays
     * continuous (no pop).
     *
     * <p>Never under a shaderpack — same rule (and reason) as {@link #needsSplit}, and the 1.21.1
     * original was gated the same way ("Never true under Iris"): the pack owns transparency, so the
     * draw goes out immediately with the pack's program. The port lost this gate, which made the
     * draw PATH switch at the alpha == 1 boundary under a pack — an immediate draw at 100% against a
     * deferred end-of-frame replay at 99.9%, a visible one-time shading jump for a change that
     * should be invisible.
     */
    public static boolean needsWholeDefer(StencilMap stencilMap, float alpha)
    {
        return alpha < 1F && isActive() && stencilMap == null && !BBSRendering.isIrisWorldForms();
    }

    /**
     * The entry point for every BBS-drawn mesh that goes through the model pipeline: decide between a
     * plain immediate draw, the opaque/translucent split, and a whole deferred draw, then issue it.
     *
     * <p>{@code variant} is the caller's own choice of depth-write and cull (see {@link ModelVariant});
     * this method only ever overrides the pass. The layer is resolved from the currently bound BBS
     * texture, exactly as the immediate path does.
     *
     * @param origin camera-space origin used as the far-to-near sort key
     */
    public static void submit(MeshData built, ModelVariant variant, Texture texture, float alpha, StencilMap stencilMap, Vector3f origin)
    {
        submit(built, variant, texture, alpha, stencilMap, origin, false);
    }

    /**
     * {@link #submit(MeshData, ModelVariant, Texture, float, StencilMap, Vector3f)} with the
     * colour overlay on: the layers resolve to their overlay twins, and a deferred command takes a
     * copy of the swatch — by flush time it holds whatever was drawn last.
     */
    /**
     * The collector this phase actually renders: the PiP/thumbnail pass registers a fresh
     * {@link FormSammler} and executes exactly that one ({@code FormSammler.mitEigenemSammler} →
     * {@code zeichnenLassen}), while {@code QueueDispatch.queue()} is the global world storage that the
     * GUI phase never executes. Submitting a cubic mesh into the global storage therefore dropped it
     * silently ({@code built.close()} with nothing drawn) — the empty Model cells. The world pass
     * registers a collector too, so preferring the registered one covers both phases; the fallback
     * keeps the old behaviour wherever neither is set.
     */
    private static net.minecraft.client.renderer.SubmitNodeCollector sammlung()
    {
        net.minecraft.client.renderer.SubmitNodeCollector registriert = FormSammler.aktiv();

        return registriert != null ? registriert : QueueDispatch.queue();
    }

    public static void submit(MeshData built, ModelVariant variant, Texture texture, float alpha, StencilMap stencilMap, Vector3f origin, boolean tinted)
    {
        if (built == null)
        {
            return;
        }

        int[] overlay = tinted ? FormOverlay.snapshot() : null;

        if (needsSplit(stencilMap, texture, alpha))
        {
            /* Opaque texels now (they write depth and occlude properly), see-through ones at flush.
             * The layer must be resolved HERE, while this form's texture is still the bound one — at
             * flush time the binding belongs to whoever drew last. */
            FormRenderCapture.Captured captured = FormRenderCapture.copy(built);
            RenderType deferred = layer(variant.withPass(PASS_TRANSLUCENT), tinted);

            /* The opaque half always writes depth, even for a flat form whose deferred half does not:
             * writing depth is the entire point of drawing it now — it is what lets the solid part of
             * the texture occlude properly instead of waiting for the sort. On 1.21.1 this fell out of
             * the global depth mask being on during the immediate draw; the flag only ever applied to
             * the replay. */
            RenderType opaque = layer(variant.withPass(PASS_OPAQUE).withDepthWrite(true), tinted);

            /* The opaque half is built here, in a phase that can hand out a collector. */
            net.minecraft.client.renderer.SubmitNodeCollector opaqueCollector = sammlung();

            if (opaqueCollector != null)
            {
                MeshReplay.submit(opaqueCollector, IDENTITY, opaque, built);
            }
            add(new BufferCommand(deferred, captured, origin, texture, null).setOverlay(overlay));
        }
        else if (needsWholeDefer(stencilMap, alpha))
        {
            /* A uniformly faded model must still layer internally the way the alpha == 1 split does:
             * texture-opaque texels first (writing depth, so they are the blend base for the shading
             * texels painted over them — a skin's second layer), texture-translucent ones after. One
             * final-alpha pass in buffer order let an overlay's shading texels blend with whatever
             * stood BEHIND the model and then depth-kill the body they were painted over — the
             * model's shading visibly jumped (toward the backdrop's tone) the moment alpha left
             * 100%. The pair partitions on the TEXTURE alpha, which at alpha == 1 is exactly the
             * split's partition — crossing the boundary changes only when the halves draw, not what
             * they blend with. Both replay the same captured bytes; equal origins keep them adjacent
             * and ordered through the stable sort (and in insertion order inside a group). */
            FormRenderCapture.Captured captured = FormRenderCapture.copy(built);

            if (texture != null && !texture.hasTranslucency())
            {
                /* No shading texels to layer — the single blended pass is already exact,
                 * and the translucent half of the pair would rasterise nothing. */
                add(new BufferCommand(layer(variant, tinted), captured, origin, texture, null).setOverlay(overlay));
            }
            else
            {
                add(new BufferCommand(layer(variant.withPass(PASS_TEX_OPAQUE), tinted), captured, origin, texture, null).setOverlay(overlay));
                add(new BufferCommand(layer(variant.withPass(PASS_TEX_TRANSLUCENT), tinted), captured, new Vector3f(origin), texture, null).setOverlay(overlay));
            }

            built.close();
        }
        else
        {
            RenderType layer = layer(variant, tinted);

            /* The form keeps its own depth split only when it is actually see-through; a fully opaque
             * form does not need the queue at all. Draw it now, through the collector, which is the only
             * submit path 26.3 leaves us in this phase (see docs/GUI-SUBMIT-TODO-26.3.md). */
            net.minecraft.client.renderer.SubmitNodeCollector collector = sammlung();

            if (collector != null)
            {
                MeshReplay.submit(collector, IDENTITY, layer, built);
            }

            built.close();
        }
    }

    /**
     * The layer for this pass, drawing through the colour overlay when the form has one — its twin
     * with BBS's swatch as the overlay texture (see {@code FormOverlay}).
     */
    private static RenderType layer(ModelVariant variant, boolean tinted)
    {
        RenderType layer = BBSShaders.getBoundModelLayer(variant);

        return tinted ? FormOverlay.withOverlay(layer) : layer;
    }

    public static void add(DrawCommand command)
    {
        if (group != null && command != group)
        {
            group.children.add(command);
        }
        else if (active)
        {
            commands.add(command);
        }
        else
        {
            /* No scope to defer into — draw right away so no pixels are lost. */
            command.draw();
        }
    }

    public static void begin()
    {
        release();

        /* Switched off, the queue never opens a scope: isActive() stays false, so no draw splits or
         * defers and add() falls through to drawing right away. That is the same single-pass path
         * forms already take under a shaderpack — every pixel is drawn, just in entity order with
         * depth writes, the way it was before this mechanism existed. */
        active = BBSSettings.translucencyQueue.get();
    }

    /**
     * Temporarily deactivate the queue: nested offscreen renders (framebuffer forms) run under their
     * own projection mid-frame and must not enqueue into the world's flush. Returns the previous
     * state for {@link #restore(boolean)}.
     */
    public static boolean suspend()
    {
        boolean wasActive = active;

        active = false;

        return wasActive;
    }

    public static void restore(boolean wasActive)
    {
        active = wasActive;
    }

    /**
     * Draw all deferred commands, far to near. Deactivates the queue — later draws (the first-person
     * hand) fall back to single-pass rendering.
     *
     * <p>Unlike 1.21.1 this loop sets no GL state: depth-write and cull ride each command's layer, and
     * the lightmap/overlay samplers are bound by the layer too.
     */
    public static void flush()
    {
        active = false;

        if (commands.isEmpty())
        {
            return;
        }

        /* TODO(1.21.11 render): 1.21.1 rebinds the main framebuffer here under Fabulous! graphics —
         * vanilla's pre-translucent bookkeeping (clear() and copyDepthFrom() on its transparency
         * framebuffers) leaves FBO 0, the window itself, bound at our flush point, and the
         * end-of-frame blit of the main framebuffer then overwrites everything drawn there.
         * Framebuffer.beginWrite(boolean) is gone, so the rebind has no expression on this branch
         * yet (the same debt as UIFilmController / UIModelBlockPanel). */

        commands.sort((a, b) -> Float.compare(b.distanceSq, a.distanceSq));

        for (DrawCommand command : commands)
        {
            try
            {
                command.draw();
            }
            catch (Exception e)
            {
                /* One malformed command must not take the rest of the frame's translucency with it. */
            }
        }

        commands.clear();
    }

    /** Drop any leftover commands (e.g. a frame whose flush point never ran). */
    private static void release()
    {
        commands.clear();

        /* A group left open by an aborted render must not leak into the next frame. */
        group = null;
        sortOrigin = null;
    }

    /* TODO(1.21.11 render): 1.21.1 sorts a FLAT single-quad command (billboard, framebuffer screen,
     * label part) by the camera's distance to the quad's PLANE rather than to its centre — a large
     * backdrop's centre swings nearer and further than nearby forms as the camera orbits, flipping
     * the paint order mid-flight. It carried a second DrawCommand constructor taking the quad's
     * camera-space plane normal (cross product of the transformed basis vectors) and a sort key of
     * (n·o)²/|n|². Not ported: submit()/BufferCommand here take an origin only, so a flat form on
     * this branch still sorts by its centre. */

    private static final PoseStack IDENTITY = new PoseStack();

    /** One captured armature per BOBJ mesh, reused by the next command instead of reallocating. */
    private static final java.util.Map<BOBJModelVAO, java.util.ArrayDeque<Matrix4f[]>> armatureSnapshots =
        new java.util.WeakHashMap<>();

    private static Matrix4f[] borrowArmature(BOBJModelVAO vao, int glieder)
    {
        java.util.ArrayDeque<Matrix4f[]> stapel = armatureSnapshots.get(vao);

        if (stapel == null)
        {
            stapel = new java.util.ArrayDeque<>();
            armatureSnapshots.put(vao, stapel);
        }

        Matrix4f[] snapshot = stapel.isEmpty() ? new Matrix4f[glieder] : stapel.removeFirst();

        if (snapshot.length != glieder)
        {
            snapshot = new Matrix4f[glieder];
        }

        return snapshot;
    }

    private static void releaseArmature(BOBJModelVAO vao, Matrix4f[] snapshot)
    {
        armatureSnapshots.get(vao).addFirst(snapshot);
    }

    public static abstract class DrawCommand
    {
        public final float distanceSq;

        /** Cull and depth-write as declared by the command; ref carries both on every command. */
        protected final boolean cull;
        protected final boolean depthWrite;

        /** The origin must be camera-space (a captured model-view translation) — it's the sort key. */
        protected DrawCommand(Vector3f cameraSpaceOrigin)
        {
            this(cameraSpaceOrigin, true, true);
        }

        protected DrawCommand(Vector3f cameraSpaceOrigin, boolean cull, boolean depthWrite)
        {
            this.distanceSq = cameraSpaceOrigin.lengthSquared();
            this.cull = cull;
            this.depthWrite = depthWrite;
        }

        /** Called once the command was drawn (or discarded); ref gives every command this hook. */
        public void release()
        {
        }

        /** The colour overlay swatch as it stood at enqueue time; null = the draw is not tinted. */
        /* protected so BufferCommand (the deferred-buffer twin) can stamp the captured overlay;
         * it was private when only the base drew immediately. */
        protected int[] overlay;

        public <T extends DrawCommand> T overlay(int[] overlay)
        {
            this.overlay = overlay;

            return (T) this;
        }

        /**
         * Put the captured swatch back before the replayed draw: the layer was resolved to its
         * overlay twin at enqueue time, but the swatch itself holds whatever the last draw of the
         * frame put there.
         */
        protected void applyOverlay()
        {
            if (this.overlay != null)
            {
                FormOverlay.restore(this.overlay);
            }
        }

        public abstract void draw();
    }

    /**
     * Replays captured geometry through a render layer. The layer carries the pass, the depth-write,
     * the cull and the texture, so the replay is a plain re-emit — the vertices were already fully
     * transformed when they were captured.
     */
    public static class BufferCommand extends DrawCommand
    {
        private final RenderType layer;

        public BufferCommand setOverlay(int[] overlay)
        {
            this.overlay = overlay;
            return this;
        }
        private final FormRenderCapture.Captured captured;

        /** The texture this capture was drawn with, kept as a FIELD for the same reason the layer is:
         *  it must be the one bound at capture time, not whatever is bound when the queue replays.
         *  Until this existed the command carried the layer only, so a replay could not say which
         *  texture the geometry belonged to -- which is what "the gun is black in the world" needs to
         *  answer. */
        private final mchorse.bbs_mod.graphics.texture.Texture texture;

        /** Capture-time model view, or null when the capture path does not carry one (the vertices
         *  were already transformed, so the layer replays them verbatim). Logged as n/a, never faked. */
        private final org.joml.Matrix4f modelView;

        public BufferCommand(RenderType layer, FormRenderCapture.Captured captured, Vector3f cameraSpaceOrigin)
        {
            this(layer, captured, cameraSpaceOrigin, null, null);
        }

        public BufferCommand(RenderType layer, FormRenderCapture.Captured captured, Vector3f cameraSpaceOrigin,
            mchorse.bbs_mod.graphics.texture.Texture texture, org.joml.Matrix4f modelView)
        {
            super(cameraSpaceOrigin);

            this.layer = layer;
            this.captured = captured;
            this.texture = texture;
            this.modelView = modelView;

            BufferCommandProtokoll.melde(layer, texture, modelView);
        }

        @Override
        public void draw()
        {
            BufferCommandProtokoll.zaehle(this.texture);

            this.applyOverlay();

            /* 26.3 has no RenderType#draw and no Tesselator buffer to rebuild into: the captured bytes go
             * straight into the collector through a custom-geometry lambda. FormRenderCapture.emit() already
             * copies vertices from the capture into any VertexConsumer, which is exactly the shape 26.3 wants. */
            net.minecraft.client.renderer.SubmitNodeCollector collector = sammlung();
            FormRenderCapture.Captured captured = this.captured;
            RenderType target = this.layer;

            if (collector != null)
            {
                collector.submitCustomGeometry(IDENTITY, target,
                    (pose, consumer) -> FormRenderCapture.emit(captured, target.primitiveTopology(), consumer));
            }


            /* The consumer below is bound to `target`'s pipeline, NOT to the mode the buffer was
             * captured in: cubes are captured as QUADS, most RenderTypes are TRIANGLES. Passing the
             * capture's own topology here asked emit() for a straight copy into a triangle pipeline,
             * so each quad reached it as (0,1,2) and the fourth vertex was dropped. emit() rewrites
             * QUADS->TRIANGLES itself, the same way the item path (FormRenderCapture:300) does. */


            /* 26.3: the captured buffer still has to be rebuilt through the new BufferBuilder/MeshData
             * path (the three TODO lines above). Until that lands this command draws nothing, which is
             * why the four TODO markers stay here instead of a silent empty if(). */
        }
    }

    /** Replays its children in insertion order; sorts against other commands as one unit. */
    public static class GroupCommand extends DrawCommand
    {
        private final List<DrawCommand> children = new ArrayList<>();

        public GroupCommand(Vector3f cameraSpaceOrigin)
        {
            super(cameraSpaceOrigin);
        }

        @Override
        public void draw()
        {
            for (DrawCommand child : this.children)
            {
                child.draw();
            }
        }
    }

    /**
     * Two probes about the texture a queued buffer carries, printed by default:
     *
     *   [BBS cmd] capture layer=<layer> tex=<id x,y|NULL> mv=<model view translation|n/a>
     *   [BBS cmd] replay  parameter|rueckfall|rueckfallLeer n=<count>
     *
     * How to read them:
     *   capture tex=id=... plus "parameter" rising -> the texture IS right at capture time; a black
     *       silhouette then comes from sampling or the pipeline, not from the texture choice;
     *   capture tex=NULL                            -> nothing was bound at capture time; fix the caller;
     *   capture tex=id=...error.png                 -> the model->texture resolution picked the
     *       error image; that is ModelTexture's chain.
     */
    static final class BufferCommandProtokoll
    {
        private static final java.util.Map<String, java.util.concurrent.atomic.AtomicInteger> ZAHLEN
            = new java.util.concurrent.ConcurrentHashMap<>();

        private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

        static void melde(RenderType layer, mchorse.bbs_mod.graphics.texture.Texture texture, org.joml.Matrix4f modelView)
        {
            int n = ZAHLEN.computeIfAbsent("capture", (k) -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();

            if (n > 8)
            {
                return;
            }

            String mv = modelView == null ? "n/a" : (modelView.m30() + "," + modelView.m31() + "," + modelView.m32());

            LOGGER.info("[BBS cmd] capture layer={} tex={} mv={}", layer,
                texture == null ? "NULL" : (texture.id + " " + texture.width + "x" + texture.height), mv);
        }

        static void zaehle(mchorse.bbs_mod.graphics.texture.Texture texture)
        {
            String zustand = texture == null ? "rueckfallLeer" : "parameter";
            int n = ZAHLEN.computeIfAbsent("replay." + zustand, (k) -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();

            if (n > 8 && n % 200 != 0)
            {
                return;
            }

            LOGGER.info("[BBS cmd] replay {} n={}", zustand, n);
        }
    }

    public static class ModelVAOCommand extends DrawCommand
    {
        private final IModelVAO vao;
        private final Supplier<RenderPipeline> pipeline;
        private final int passMode;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final float r, g, b, a;
        private final int light;
        private final int overlay;

        /** The two-pass translucent replay (BBS model shader). */
        public ModelVAOCommand(IModelVAO vao, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            this(vao, BBSShaders::getModel, PASS_TRANSLUCENT, false, texture, modelView, normalMat, r, g, b, a, light, overlay, cull);
        }

        public ModelVAOCommand(IModelVAO vao, Supplier<RenderPipeline> pipeline, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            super(modelView.getTranslation(new Vector3f()), cull, depthWrite);

            this.vao = vao;
            this.pipeline = pipeline;
            this.passMode = passMode;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            this.light = light;
            this.overlay = overlay;
        }

        @Override
        public void draw()
        {
            if (this.texture != null)
            {
                BBSModClient.getTextures().bindTexture(this.texture);
            }

            /* 26.2: die Durchgangsart reist als Parameter mit, statt vorher am Shader
             * gesetzt und danach zurueckgestellt zu werden. Das Zuruecksetzen entfaellt
             * damit ersatzlos — ein Parameter kann keine fremde Zeichnung einfaerben. */
            /* Die Textur GEHT AUSDRUECKLICH MIT (Sampler0 des Zuges). Sie global zu binden
             * -- die Zeile darueber -- erreicht den Durchgang seit 26.2 nicht mehr; ohne den
             * Parameter zeichnet der aufgeschobene Zug weiss (Aufgabe 99). Der Rueckfall in
             * ModelVAORenderer greift hier bewusst NICHT als Entwurf: zwischen Einreihen und
             * Zeichnen liegt der Rest des Bildes, die globale Bindung waere dann geraten. */
            ModelVAORenderer.render(this.pipeline.get(), this.vao, this.modelView, this.normalMat,
                this.r, this.g, this.b, this.a, this.light, this.overlay, this.passMode, 0, this.texture);
        }
    }

    public static class BOBJCommand extends DrawCommand
    {
        private final BOBJModelVAO vao;
        private final Supplier<RenderPipeline> pipeline;
        private final int passMode;
        private final Matrix4f[] armatureSnapshot;
        private final int uploadCount;
        private final boolean gpuSkin;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final float r, g, b, a;
        private final int light;
        private final int overlay;
        private final float emission;

        /** The two-pass translucent replay (BBS model shader). */
        public BOBJCommand(BOBJModelVAO vao, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            this(vao, armatureSnapshot, uploadCount, texture, modelView, normalMat, r, g, b, a, light, overlay, 0F, cull);
        }

        public BOBJCommand(BOBJModelVAO vao, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, float emission, boolean cull)
        {
            this(vao, BBSShaders::getModel, PASS_TRANSLUCENT, false, armatureSnapshot, uploadCount, texture, modelView, normalMat, r, g, b, a, light, overlay, emission, cull);
        }

        public BOBJCommand(BOBJModelVAO vao, Supplier<RenderPipeline> pipeline, int passMode, boolean depthWrite, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, boolean cull)
        {
            this(vao, pipeline, passMode, depthWrite, armatureSnapshot, uploadCount, texture, modelView, normalMat, r, g, b, a, light, overlay, 0F, cull);
        }

        public BOBJCommand(BOBJModelVAO vao, Supplier<RenderPipeline> pipeline, int passMode, boolean depthWrite, Matrix4f[] armatureSnapshot, int uploadCount, Texture texture, Matrix4f modelView, Matrix3f normalMat, float r, float g, float b, float a, int light, int overlay, float emission, boolean cull)
        {
            super(modelView.getTranslation(new Vector3f()), cull, depthWrite);

            this.vao = vao;
            this.pipeline = pipeline;
            this.passMode = passMode;
            this.armatureSnapshot = armatureSnapshot;
            this.uploadCount = uploadCount;
            this.gpuSkin = vao.gpuSkinAktiv();
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            this.light = light;
            this.overlay = overlay;
            this.emission = emission;
        }

        @Override
        public void draw()
        {
            /* Die Pipeline holt der Zeichenaufruf selbst — siehe unten. */

            if (this.texture != null)
            {
                BBSModClient.getTextures().bindTexture(this.texture);
            }

            if (this.vao.getUploadCount() != this.uploadCount)
            {
                this.vao.updateMesh(null, this.armatureSnapshot, this.gpuSkin);
            }

            /* BOBJModelVAO steht jetzt auf GpuBuffer und implementiert IModelVAO — der
             * Befehl geht damit denselben Weg wie ModelVAOCommand, und this.passMode
             * reist als Parameter mit statt vorher gesetzt zu werden. */
            /* Die Textur GEHT AUSDRUECKLICH MIT (Sampler0 des Zuges). Sie global zu binden
             * -- die Zeile darueber -- erreicht den Durchgang seit 26.2 nicht mehr; ohne den
             * Parameter zeichnet der aufgeschobene Zug weiss (Aufgabe 99). Der Rueckfall in
             * ModelVAORenderer greift hier bewusst NICHT als Entwurf: zwischen Einreihen und
             * Zeichnen liegt der Rest des Bildes, die globale Bindung waere dann geraten. */
            ModelVAORenderer.render(this.pipeline.get(), this.vao, this.modelView, this.normalMat,
                this.r, this.g, this.b, this.a, this.light, this.overlay, this.passMode, 0, this.texture, this.emission);
        }

        @Override
        public void release()
        {
            releaseArmature(this.vao, this.armatureSnapshot);
        }
    }

    public static class NetzBefehl extends DrawCommand
    {
        private final GehaltenesNetz netz;
        private final Supplier<RenderPipeline> shader;
        private final int passMode;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final Runnable preDraw;
        private final Runnable postDraw;
        private final com.mojang.renderpearl.api.commands.RenderPass.RenderArea area;

        /** Der geteilte halbdurchsichtige Durchgang: nur die durchscheinenden Texel, ohne Tiefenschreiben. */
        public NetzBefehl(GehaltenesNetz netz, Supplier<RenderPipeline> shader, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            this(netz, shader, PASS_TRANSLUCENT, false, texture, modelView, normalMat, cameraSpaceOrigin, cull, preDraw, postDraw);
        }

        public NetzBefehl(GehaltenesNetz netz, Supplier<RenderPipeline> shader, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            super(cameraSpaceOrigin, cull, depthWrite);

            this.netz = netz;
            this.shader = shader;
            this.passMode = passMode;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.preDraw = preDraw;
            this.postDraw = postDraw;
            this.area = mchorse.bbs_mod.graphics.Zeichenbereich.aktiv();
        }

        @Override
        public void draw()
        {
            RenderPipeline pipeline = this.shader.get();

            /* Die gewaehlte Pipeline traegt Tiefenschreiben und Cull dieses Befehls. Nur
             * fuer BBS' eigene Modell-Pipelines gibt es die Varianten; eine fremde
             * Pipeline (etwa eine Vanilla-Ebene) bringt ihren Zustand selbst mit. */
            if (ModelVAOPipeline.istModellPipeline(pipeline))
            {
                pipeline = ModelVAOPipeline.waehlenVerschraenkt(this.cull, this.depthWrite);
            }

            if (this.preDraw != null)
            {
                this.preDraw.run();
            }

            com.mojang.renderpearl.api.buffers.GpuBufferSlice block = ModelVAORenderer.blockScheibeFuer(
                this.normalMat != null ? this.normalMat : new Matrix3f(),
                net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                this.passMode, 0);

            this.netz.zeichnen(pipeline, this.modelView, null,
                this.texture == null ? null : SofortZeichner.modellTextur(this.texture), null,
                (durchgang) -> durchgang.setUniform(ModelVAOPipeline.MODELL_BLOCK, block));

            if (this.postDraw != null)
            {
                this.postDraw.run();
            }
        }

        @Override
        public void release()
        {
            this.netz.close();
        }

        /** Same captured geometry and callbacks, recorded by the stock pack entity producer. */
    

        /**
         * Same captured geometry, submitted through the held mesh instead of the vitrail integration.
         *
         * <p>ref 走 vitrail retained mesh；本树无该集成，改走 MeshReplay 重放 —— 准确地说，走
         * {@link #draw()} 使用的 GehaltenesNetz 路径：本树没有
         * {@code integrations.vitrail.VitrailRetainedMesh}/{@code VitrailRetainedParticles} 可调用。
         * 语义不变（把已捕获几何交给本 pass 立即绘制），只是提交端不同。
         */
        public void drawVitrail()
        {
            if (this.preDraw != null) this.preDraw.run();
            try
            {
                this.draw();
            }
            finally
            {
                if (this.postDraw != null) this.postDraw.run();
            }
        }
    }


    /**
     * Replays a captured mesh through the deferred translucent queue. Ref keeps this command in
     * this very file next to DrawCommand/BufferCommand; it is the carrier the port was missing, so
     * submit() can hand over geometry instead of a BufferBuilder.
     */
    public static class NetzBefehl extends DrawCommand
    {
        private static boolean vitrailGemeldet;

        private final GehaltenesNetz netz;
        private final Supplier<RenderPipeline> shader;
        private final int passMode;
        private final Texture texture;
        private final Matrix4f modelView;
        private final Matrix3f normalMat;
        private final Runnable preDraw;
        private final Runnable postDraw;

        /** Der geteilte halbdurchsichtige Durchgang: nur die durchscheinenden Texel, ohne Tiefenschreiben. */
        public NetzBefehl(GehaltenesNetz netz, Supplier<RenderPipeline> shader, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            this(netz, shader, PASS_TRANSLUCENT, false, texture, modelView, normalMat, cameraSpaceOrigin, cull, preDraw, postDraw);
        }

        public NetzBefehl(GehaltenesNetz netz, Supplier<RenderPipeline> shader, int passMode, boolean depthWrite, Texture texture, Matrix4f modelView, Matrix3f normalMat, Vector3f cameraSpaceOrigin, boolean cull, Runnable preDraw, Runnable postDraw)
        {
            super(cameraSpaceOrigin, cull, depthWrite);

            this.netz = netz;
            this.shader = shader;
            this.passMode = passMode;
            this.texture = texture;
            this.modelView = modelView;
            this.normalMat = normalMat;
            this.preDraw = preDraw;
            this.postDraw = postDraw;
        }

        @Override
        public void draw()
        {
            RenderPipeline pipeline = this.shader.get();

            /* Die gewaehlte Pipeline traegt Tiefenschreiben und Cull dieses Befehls. Nur
             * fuer BBS eigentliche Modell-Pipelines gibt es die Varianten; eine fremde
             * Pipeline (etwa eine Vanilla-Ebene) bringt ihren Zustand selbst mit. */
            if (ModelVAOPipeline.istModellPipeline(pipeline))
            {
                pipeline = ModelVAOPipeline.waehlenVerschraenkt(this.cull, this.depthWrite);
            }

            if (this.preDraw != null)
            {
                this.preDraw.run();
            }

            com.mojang.renderpearl.api.buffers.GpuBufferSlice block = ModelVAORenderer.blockScheibeFuer(
                this.normalMat != null ? this.normalMat : new Matrix3f(),
                net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                this.passMode, 0);

            this.netz.zeichnen(pipeline, this.modelView, null,
                this.texture == null ? null : SofortZeichner.modellTextur(this.texture), null,
                (durchgang) -> durchgang.setUniform(ModelVAOPipeline.MODELL_BLOCK, block));

            if (this.postDraw != null)
            {
                this.postDraw.run();
            }
        }

        @Override
        public void release()
        {
            this.netz.close();
        }

        /** Same captured geometry, recorded by the stock pack entity producer.
         *  bbs2-render-port: integrations.vitrail is not carried in this pass, so the retained
         *  particle/mesh producers ref calls here stay disabled until that round. */
        public void drawVitrail()
        {
            if (!vitrailGemeldet)
            {
                vitrailGemeldet = true;
                System.out.println("[bbs2-render-port] NetzBefehl.drawVitrail disabled: integrations.vitrail is not carried (see docs/BBS2-RENDER-PORT.md).");
            }
        }
    }

}
