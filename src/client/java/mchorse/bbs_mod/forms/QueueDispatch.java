package mchorse.bbs_mod.forms;
import net.minecraft.client.gui.render.GuiRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import net.minecraft.client.renderer.SubmitNodeStorage;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import java.util.OptionalDouble;
/**
 * BBS's own command queue + flusher for drawing vanilla-rendered things (entities, their held
 * items, name-tag text, fire) OUTSIDE the world's entity pass — in the film's form pass and in
 * UI viewports.
 *
 * <p>The 1.21.2 render-state split removed every immediate entity-drawing API: renderers only
 * <em>submit commands</em> into an {@link SubmitNodeCollector}, and the queue is flushed
 * once per frame by the world's {@link FeatureRenderDispatcher}. BBS draws forms at its own moments
 * (AFTER_ENTITIES, editor FBO passes), so it owns a private queue and flushes it synchronously:
 * submit through {@link #queue()}, then {@link #flush()} right after. The dispatcher is built
 * over {@link FormUtilsClient#getProvider()} — the BBS recolor/substitution provider — so every
 * command family renders through the same {@code MultiBufferSource} the rest of the form
 * pipeline uses (and the substitution hooks keep working).
 *
 * <p>Layered customs (the new particle path) are deliberately NOT flushed through the vanilla
 * {@code LayeredCustomCommandRenderer}: it binds the client framebuffer directly (checked against
 * the 1.21.11 bytecode), which would punch UI-viewport draws onto the screen. Nothing BBS submits
 * uses them; the world's own particles go through the world's dispatcher as always.
 *
 * <p>Render thread only, non-reentrant by design (a flush must complete before the next submit
 * cycle; nested form-in-form draws all land in the same cycle before the single flush).
 */
public class QueueDispatch
{

    /** Distinct flush failures already logged, so a per-frame error cannot flood the log. */
    private static final java.util.Set<String> reportedFailures = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static FeatureRenderDispatcher dispatcher;
    /** 26.3 allows exactly one StagedVertexBuffer.upload() between two endDraw() calls, and the
     *  level's RenderBuffers (shared with the engine's dispatcher) is already uploaded while the
     *  borrowed solid pass runs - a second prepareFrame on it throws "Already uploaded" (U1/queue
     *  bug, see REPORT-queue.md). A private RenderBuffers gives BBS its own staged buffer, so
     *  sequential prepare/close cycles per frame are legal again. */
    private static net.minecraft.client.renderer.RenderBuffers bbsBuffers;
    private static SubmitNodeStorage storage;
    private static boolean flushedWarning;
    private static boolean pendingOverflow;

    /** Der GUI-Pass-Hinweis wird einmal protokolliert, nicht je Vorschau-Kachel. */
    private static boolean guiPassGemeldet;
    /** Summe der in der GUI-Phase verworfenen Flushes, gemeldet pro {@link #GUI_PHASE_MELDE_INTERVALL}. */
    private static long guiPhaseVerworfenSeit;
    private static long guiPhaseLetzteMeldung;
    private static long guiPhaseSeit;
    private static final long GUI_PHASE_MELDE_INTERVALL = 60_000L;

    /**
     * True from LevelRenderer.render() HEAD to RETURN. 26.3 runs the whole world inside one
     * FrameGraph pass, and a CommandEncoder refuses a second createRenderPass while one is open
     * ("Close the existing render pass before creating a new one!"). Form renderers call flush()
     * from inside that pass, so the call only parks the nodes; the pass is opened once on RETURN.
     */
    private static int levelPassTiefe;

    /** One deferred flush: nodes plus the off-screen target they were recorded for. */
    private static final class Pending
    {
        private final SubmitNodeStorage nodes;
        private final GpuTextureView color;
        private final GpuTextureView depth;

        private Pending(SubmitNodeStorage nodes, GpuTextureView color, GpuTextureView depth)
        {
            this.nodes = nodes;
            this.color = color;
            this.depth = depth;
        }
    }

    private static final java.util.List<Pending> pending = new java.util.ArrayList<>();

    /**
     * Where {@link #flush()} draws, when a caller wants an off-screen image (a framebuffer form's own
     * target, an editor preview, a film stencil). 26.3 has no RenderSystem.outputColorTextureOverride;
     * the pass BBS creates in flush() is the only place that choice still exists. Null = the client's
     * main render target.
     */
    public static GpuTextureView colorOverride;
    public static GpuTextureView depthOverride;

    /**
     * 26.3 的 {@code FeatureRenderDispatcher} 不再是一个"队列"：构造参数变成
     * {@code (RenderBuffers, ModelManager, AtlasManager, Font, GameRenderState)}，渲染走
     * {@code prepareFrame(storage)} + {@code renderAllFeatures(RenderPass, PreparedFrame)}。
     * 这里只负责把这两样东西造出来，不改变调用方语义。
     */
    private static FeatureRenderDispatcher get()
    {
        if (dispatcher == null)
        {
            Minecraft mc = Minecraft.getInstance();

            if (bbsBuffers == null)
            {
                bbsBuffers = new RenderBuffers(1);
            }

            dispatcher = new FeatureRenderDispatcher(
                bbsBuffers,
                mc.getModelManager(),
                mc.getAtlasManager(),
                mc.font,
                mc.gameRenderer.gameRenderState()
            );
        }

        return dispatcher;
    }

    /**
     * Mirror vanilla's once-per-frame {@code RenderBuffers.endFrame}; otherwise every
     * {@code prepareFrame} would acquire a fresh GpuBuffer and nothing would return it to the pool.
     * Called from {@link #beginLevelPass()} (frame start, after the previous frame finished).
     */
    public static void endFrame()
    {
        if (bbsBuffers != null)
        {
            bbsBuffers.endFrame();
        }
    }

    /**
     * The collector itself. 26.3 renamed the concept: {@code SubmitNodeStorage} implements
     * {@code SubmitNodeCollector}, so it *is* the queue — the dispatcher only renders it.
     */
    public static SubmitNodeStorage storage()
    {
        if (storage == null)
        {
            storage = new SubmitNodeStorage();
        }

        return storage;
    }

    /**
     * When an outer caller already owns a submit pass, geometry has to land in *that* collector instead of
     * the global storage: an item drawn by vanilla's special-model pipeline runs inside its own collector,
     * and nodes parked in the global storage are only ever replayed by the level pass, so they either show
     * up somewhere else or not at all. Set by {@code FormRenderCapture.submitForm} for the duration of a
     * special-renderer draw and restored afterwards (nested form-in-form keeps the outer one).
     */
    private static SubmitNodeCollector override;

    public static SubmitNodeCollector queue()
    {
        return override != null ? override : storage();
    }

    /** Route every {@code queue()} submit to {@code collector} until {@link #popQueue}. Returns the previous. */
    public static SubmitNodeCollector pushQueue(SubmitNodeCollector collector)
    {
        SubmitNodeCollector previous = override;

        override = collector;

        return previous;
    }

    public static void popQueue(SubmitNodeCollector previous)
    {
        override = previous;
    }

    /** The dispatcher itself — {@code ImmediateGui} builds its private GuiRenderer over it. */
    public static FeatureRenderDispatcher dispatcher()
    {
        return get();
    }

    /**
     * Render everything submitted since the last flush through the BBS provider. The caller still
     * owns the provider's {@code draw()} (this only replays commands into it), matching how the
     * other form renderers batch-then-draw.
     */
    public static void beginLevelPass()
    {
        /* Tiefe statt Flag: ein zweiter LevelRenderer.render() waehrend des ersten (Zweitkamera,
         * Bild-in-Bild-Ansicht, Filmexport) darf den ersten nicht beim eigenen RETURN
         * "beenden" - sonst meldet levelPassOpen() mitten im aeusseren Weltpass "zu". */
        levelPassTiefe++;

        if (levelPassTiefe != 1)
        {
            return;
        }

        /* The previous frame is fully done: recycle the private RenderBuffers' staged buffers. */
        endFrame();
    }

    public static void endLevelPass()
    {
        if (levelPassTiefe == 0)
        {
            return;
        }

        levelPassTiefe--;
    }

    /**
     * Wahr, solange {@code LevelRenderer.render()} laeuft (zwischen HEAD- und RETURN-Injektion).
     *
     * <p>In dieser Phase leiht sich BBS den laufenden Welt-Pass ({@code DrawPassLease.borrowExisting},
     * {@code NativeDrawPassScope}) und zeichnet normal. Nur ausserhalb - also in der GUI-Phase - gibt
     * es keinen Pass zum Ausleihen, und dort werfen eigener Pass und Pufferhochladen. Die
     * Grafikschicht braucht die Auskunft, um "fremder Pass = Welt" von "fremder Pass = GUI" zu
     * unterscheiden.</p>
     */
    public static boolean levelPassOpen()
    {
        return levelPassTiefe > 0;
    }

    /**
     * Throw away everything queued without drawing it.
     *
     * <p>Needed while the off-screen preview's replay is switched off: the preview still collects form
     * submissions (its context points at this storage), and without a flush they would accumulate one
     * frame's worth of meshes per frame until the client runs out of memory.</p>
     */
    public static void discard()
    {
        storage = new SubmitNodeStorage();
    }

    public static void flush()
    {
        if (override != null)
        {
            /* The outer caller owns the submit pass (item special renderer, PiP preview). Nodes were written
             * straight into its collector, so replaying them here would draw a second copy - and opening a
             * pass while vanilla has one open throws ("Close the existing render pass..."). No-op instead. */
            return;
        }

        boolean geliehenerPass = false;

        if (levelPassTiefe > 0)
        {
            /* The level owns the only pass this frame until LevelRenderer.render() returns. Park the
             * nodes; a scoped off-screen target (framebuffer form, editor preview) must be parked with
             * them, or its draws would land on the screen instead of into its own image. */
            if (colorOverride != null || depthOverride != null)
            {
                /* Bounded on purpose. If LevelRenderer's RETURN never runs (an exception thrown between the HEAD and
                 * RETURN injections leaves levelPassTiefe stuck), every preview would park one more Pending per frame
                 * and drainPending would bail out on the same flag: memory climbs until the client freezes, and the
                 * log shows nothing. Drop past the cap instead, and say so once. */
                if (pending.size() >= 64)
                {
                    if (!pendingOverflow)
                    {
                        pendingOverflow = true;
                        org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").warn(
                            "[queue-dispatch] 64 deferred flushes parked and LevelRenderer has not returned - "
                                + "dropping the newest instead of growing without bound (look for a failed level pass)");
                    }
                }
                else
                {
                    pending.add(new Pending(storage(), colorOverride, depthOverride));
                }

                storage = new SubmitNodeStorage();
                return;
            }

            /* The engine's own solid pass is lent to us right now: AFTER_SOLID_FEATURES fires
             * inside LevelRenderer#executeSolid (see NativeDrawPassLogik), so this is the one place
             * in the level pass where BBS may draw -- into the pass that is already open, borrowing
             * it. Parking here instead was what pushed every world model into a "bbs_submit" pass
             * of our own after LevelRenderer.render() returned, i.e. outside the world image.
             * Scoped targets (off-screen preview, framebuffer form) were handled above and still
             * park: they need a pass of their own and one cannot be created in here. */
            if (!mchorse.bbs_mod.graphics.NativeDrawPassScope.active())
            {
                return;
            }

            geliehenerPass = true;
        }

        /* Not Fremdpass.guiPass() here: asking Fremdpass costs a PassGuard line per call, and in
         * the world phase the shared encoder is legitimately inside the pass we borrowed. */
        if (!geliehenerPass && mchorse.bbs_mod.graphics.Fremdpass.offen())
        {
            /* Ein fremder Pass ist offen, aber nicht der Weltdurchgang: das ist die GUI-Phase.
             * Was hier eingereiht wurde (Vanilla-Netze einer Vorschau), gehoert in das Bild des
             * Panels und nicht auf den Bildschirm; ein spaeteres Nachholen wuerde es an der
             * falschen Stelle malen, ein sofortiges Oeffnen eines Passes wirft
             * ("Close the existing render pass before creating a new one!"). Die Vorschau selbst
             * zeichnet ihre BBS-Geometrie im PiP-Durchgang (Miniaturschlange, ref
             * ui/framework/elements/utils/vorschau/Miniatursammler), diese Knoten sind
             * ui/framework/elements/utils/vorschau/MiniaturSammelRenderer). */
            if (!guiPassGemeldet)
            {
                guiPassGemeldet = true;
                org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").warn(
                    "[queue-dispatch] a foreign render pass is open (GUI phase) - dropping the nodes"
                        + " submitted there instead of opening a second pass");
            }

            /* Nicht nur einmal melden: waechst der Zaehler staendig, routet etwas Massives aus der
             * Weltphase in die GUI-Phase und das Verwerfen deckt einen Routing-Fehler zu. Darum eine
             * Summe pro Intervall statt einer Zeile pro Frame. */
            guiPhaseVerworfenSeit++;

            long jetzt = System.currentTimeMillis();

            if (guiPhaseLetzteMeldung == 0L)
            {
                guiPhaseLetzteMeldung = jetzt;
                guiPhaseSeit = jetzt;
            }
            else if (jetzt - guiPhaseLetzteMeldung >= GUI_PHASE_MELDE_INTERVALL)
            {
                org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").warn(
                    "[BBS queue] gui-phase dropped=" + guiPhaseVerworfenSeit + " in " + (jetzt - guiPhaseSeit) + " ms");

                guiPhaseVerworfenSeit = 0L;
                guiPhaseLetzteMeldung = jetzt;
                guiPhaseSeit = jetzt;
            }

            storage = new SubmitNodeStorage();

            return;
        }

        flushNow(storage(), colorOverride, depthOverride);
        storage = new SubmitNodeStorage();
    }

    /** Replay everything parked while the level's pass was open, then the main-target nodes. */
    public static void drainPending()
    {
        if (levelPassTiefe > 0)
        {
            return;
        }

        mchorse.bbs_mod.forms.WorldProbe.drain(pending.size());

        for (Pending entry : pending)
        {
            flushNow(entry.nodes, entry.color, entry.depth);
        }

        pending.clear();

        SubmitNodeStorage nodes = storage();

        if (nodes != null)
        {
            /* World-phase submits are camera-relative: vanilla's entity pass only translates by
             * (entity - camera), and the camera rotation is part of the global model view. This
             * runs after LevelRenderer.render popped its view rotation from the model-view stack,
             * so replaying here would snapshot an identity DynamicTransforms (RenderType.prepare
             * reads RenderSystem.getModelViewStack()) and draw every deferred form / submitted
             * entity unrotated - the model follows the camera instead of staying in the world.
             * Re-apply the view rotation the world was rendered with for this replay only. */
            org.joml.Matrix4fStack modelView = RenderSystem.getModelViewStack();

            modelView.pushMatrix();
            modelView.mul(mchorse.bbs_mod.client.BBSRendering.camera);

            try
            {
                flushNow(nodes, null, null);
            }
            finally
            {
                modelView.popMatrix();
            }
        }

        storage = new SubmitNodeStorage();
    }

    private static void flushNow(SubmitNodeStorage nodes, GpuTextureView colorOverride, GpuTextureView depthOverride)
    {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = mc.gameRenderer == null ? null : mc.gameRenderer.mainRenderTarget();
        GpuTextureView color = colorOverride != null ? colorOverride : (target == null ? null : target.getColorTextureView());
        GpuTextureView depth = depthOverride != null ? depthOverride : (target == null ? null : target.getDepthTextureView());

        if (color == null)
        {
            if (!flushedWarning)
            {
                flushedWarning = true;
                org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").warn(
                    "[queue-dispatch] flush() has no target to draw into: no override and no client main render target");
            }

            return;
        }

        /* 26.3 deleted FeatureRenderDispatcher#render(): a frame is prepared from the queue and then
         * replayed into a RenderPass the caller owns. Outside the world phase BBS owns one here,
         * which is also why the off-screen targets above work at all - the engine never sees that
         * pass. Inside the world phase the engine's own solid pass is lent to us instead (see
         * NativeDrawPassLogik); replaying into it is the only way the models end up in the world
         * image, because a second pass there is refused and a pass of our own opened after
         * LevelRenderer.render() returns lands outside it. */
        /* PreparedFrame is a single reusable instance that refuses a second begin() until it is
         * closed ("PreparedFrame already in use"), and this method runs once per target, so the
         * frame has to be released with the pass. */
        /* An off-screen target (editor preview, framebuffer form) must start empty: clearing it with a
         * separate clearColorAndDepthTextures() call while the level's pass is still open throws
         * "Close the existing render pass before creating a new one", and the caller swallowed that as
         * "the panel is empty". Expressing the clear as the pass load-op instead does it inside the pass
         * we own. The main target must NOT be cleared - that would erase the world. */
        boolean clear = colorOverride != null;
        Optional<org.joml.Vector4fc> clearColor = clear ? Optional.of(new org.joml.Vector4f(0F, 0F, 0F, 0F)) : Optional.empty();
        OptionalDouble clearDepth = clear ? OptionalDouble.of(0D) : OptionalDouble.empty();

        FeatureRenderDispatcher dispatcher = get();
        FeatureRenderDispatcher.PreparedFrame prepared;

        try
        {
            prepared = dispatcher.prepareFrame(nodes);
        }
        catch (Throwable t)
        {
            /* Preparing builds every feature group, so a bad vertex throws HERE - before the frame is
             * handed out. The dispatcher owns one reusable PreparedFrame and it stays "in use" after a
             * failed begin, which turned one rendering bug into "PreparedFrame already in use" for every
             * later frame. Releasing the dispatcher restores a usable state; the failure itself is
             * reported once per distinct message so the log stays readable. */
            try
            {
                dispatcher.close();
            }
            catch (Throwable ignored)
            {}

            /* close() only closes the feature renderers; the PreparedFrame stays "in use" after a
             * failed begin() and is never returned, so every later flush would throw
             * "PreparedFrame already in use" for the rest of the session. Rebuild next flush. */
            QueueDispatch.dispatcher = null;

            if (reportedFailures.add(t.getClass().getSimpleName() + ": " + t.getMessage()))
            {
                org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").error(
                    "[queue-dispatch] preparing the submit queue failed; releasing the dispatcher", t);
            }

            return;
        }

        RenderPass geliehen = mchorse.bbs_mod.graphics.NativeDrawPassScope.matching(color, depth);

        try (FeatureRenderDispatcher.PreparedFrame frame = prepared)
        {
            if (geliehen != null)
            {
                /* The engine's solid pass is open right now and writes into these same views:
                 * replay into it. Wrapped because a feature group may still try to upload a buffer,
                 * which the shared encoder refuses while a pass is open - one failed replay must
                 * not take the whole frame down. */
                try
                {
                    FeatureRenderDispatcher.renderAllFeatures(geliehen, frame);
                    mchorse.bbs_mod.forms.WorldProbe.zeile("submit-pass borrowed");
                }
                catch (Throwable t)
                {
                    if (reportedFailures.add(t.getClass().getSimpleName() + ": " + t.getMessage()))
                    {
                        org.slf4j.LoggerFactory.getLogger("BBS/queue-dispatch").error(
                            "[queue-dispatch] replaying into the borrowed world pass failed; dropping these nodes", t);
                    }
                }

                return;
            }

            CommandEncoder encoder = mchorse.bbs_mod.graphics.PassGuard.encoder();
            RenderPass pass = depth != null
                ? encoder.createRenderPass(() -> "bbs_submit", color, java.util.Optional.empty(), depth, clearDepth)
                : encoder.createRenderPass(() -> "bbs_submit", color, java.util.Optional.empty());

            try (pass)
            {
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }
        }

    }

    /**
     * A camera render state for the active vanilla camera — fire billboards read its orientation.
     */
    public static CameraRenderState cameraState()
    {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        CameraRenderState state = new CameraRenderState();
        Vec3 pos = camera.position();

        state.initialized = true;
        state.pos = pos;
        state.blockPos = camera.blockPosition();
        state.orientation = new Quaternionf(camera.rotation());
        state.xRot = camera.xRot();
        state.yRot = camera.yRot();

        return state;
    }
}
