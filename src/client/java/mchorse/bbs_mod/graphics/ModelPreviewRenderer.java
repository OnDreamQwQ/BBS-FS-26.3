package mchorse.bbs_mod.graphics;

import org.joml.Matrix4f;

/**
 * The in-panel 3D preview's shared gate.
 *
 * <p>This class used to own an off-screen colour+depth target and an imperative pass, driven from the
 * client tick. That is what broke the client: the engine owns one reusable frame per frame, and a preview
 * that prepared it from a tick and then failed inside the draw left the command encoder believing a pass
 * was still open, so the next glyph bake died with "Close the existing render pass". The rendering itself
 * now lives in the PiP miniatures ({@code Miniaturschlange} / {@code MiniaturSammelRenderer}, ref
 * {@code ui/framework/elements/utils/vorschau/MiniaturSammelRenderer}) and the panel preview in
 * {@code VorschauModellRenderer}; what is left here is the thin state the form primitives still read,
 * plus the projection the gizmo lens borrows.</p>
 * <p>{@link #ACTIVE} + {@link #TEXTURE} form the gate {@code ModelInstance.render} and the BOBJ path check
 * to route cubic geometry into the active {@code BBSRenderContext} instead of the
 * world's deferred queue. {@code ModelFormRenderer.render3D} sets {@link #TEXTURE} to the adopted model
 * texture while {@link #ACTIVE}.</p>
 */
public class ModelPreviewRenderer
{
    /** Set true by the orchestrator around {@code renderUserModel} so the cubic path draws into a vanilla layer. */
    public static boolean ACTIVE = false;

    /**
     * The projection the current preview is drawn through, or null outside one. The GPU rewrite left no
     * global projection to read back, so anything that must know the matrix it is drawn through (the gizmo
     * lens) reads it here instead of falling back to the world's, which describes a different frame.
     */
    public static Matrix4f PROJECTION = null;

    /** Adopted {@link net.minecraft.resources.Identifier} of the current model texture (set by {@code ModelFormRenderer}). */
    public static net.minecraft.resources.Identifier TEXTURE = null;

    /**
     * The node collector of the frame that is currently painting an in-panel preview. Picture-in-picture
     * renderers receive one in {@code renderToTexture()}, and the GUI itself has no custom-geometry entry,
     * so the preview branches in {@code ModelInstance} / {@code BOBJModelVAO} submit through this instead of
     * a stub.
     */
    public static net.minecraft.client.renderer.SubmitNodeCollector COLLECTOR = null;

    /**
     * Preview geometry is built with the camera stack ALREADY folded into the vertices (CubicRenderer and
     * BOBJModelVAO both transform while they write). Submitting it against that same stack applies the base
     * matrix twice: the model lands scaled and offset outside its cell, which reads as an empty panel.
     * Everything preview-related therefore submits against this identity.
     */
    public static final com.mojang.blaze3d.vertex.PoseStack IDENTITY = new com.mojang.blaze3d.vertex.PoseStack();

    private static int previewTraces;

    /**
     * Pipelines already reported as unusable from the preview, so each one warns once instead of every frame.
     */
    private static final java.util.Set<String> skippedLayers = new java.util.HashSet<>();

    /**
     * Whether {@code layer}'s pipeline is one of the engine's own ({@code minecraft:...}) and can therefore be
     * executed by {@link net.minecraft.client.renderer.feature.FeatureRenderDispatcher}.
     *
     * <p>BBS pipes cannot. The engine's draw path sets a pipeline's uniforms <i>by name</i> — DynamicTransforms,
     * Projection, Fog, Sampler0 … — against whatever program the submitted RenderType carries, and a BBS shader's
     * uniform table holds different bindings at those indices. The pass then reaches
     * {@code GlCommandEncoder.setupDraw} with a UBO slot that nobody filled and dies with
     * {@code Cannot invoke "GpuBufferSlice.buffer()" because "bufferView" is null} — inside
     * {@code renderAllFeatures}, i.e. past every try/catch we own, taking the whole frame down
     * (crash 2026-12-10 21:03:56). BBS's own passes execute those pipelines directly and never go through the
     * engine's feature executor, which is why the same layers are fine there.</p>
     */
    public static boolean isEngineLayer(net.minecraft.client.renderer.rendertype.RenderType layer)
    {
        if (layer == null)
        {
            return false;
        }

        com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline = layer.pipeline();

        if (pipeline == null || pipeline.getLocation() == null)
        {
            return false;
        }

        return "minecraft".equals(pipeline.getLocation().getNamespace());
    }

    /** Report a pipeline dropped from the preview (once per pipeline, capped). */
    public static void skipLayer(String location)
    {
        if (skippedLayers.size() < 12 && skippedLayers.add(location))
        {
            org.slf4j.LoggerFactory.getLogger("BBS/preview").warn(
                "[BBS-PREVIEW] dropped geometry on non-engine pipeline " + location
                    + " — the engine's feature executor cannot run BBS pipelines (see ModelPreviewRenderer#isEngineLayer)");
        }
    }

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

    private static boolean enterLogged;

    /**
     * One line per session when a preview draw actually reaches the capture branch. The gate used to require
     * {@link #TEXTURE}, which the legacy bracket now sets to null, so the branch never ran and nothing at all
     * was printed — "panel stays empty with zero diagnostics". This line proves the branch was entered.
     */
    public static void enter(String who, boolean texture, boolean context)
    {
        if (enterLogged)
        {
            return;
        }

        enterLogged = true;

        org.slf4j.LoggerFactory.getLogger("BBS/preview").info(
            "[BBS mesh] preview-enter who=" + who + " active=" + ACTIVE + " tex=" + (texture ? "bound" : "none")
                + " ctx=" + (context ? "on" : "off"));
    }

    public static net.minecraft.client.renderer.SubmitNodeCollector collector()
    {
        return COLLECTOR != null ? COLLECTOR : mchorse.bbs_mod.forms.QueueDispatch.queue();
    }
}
