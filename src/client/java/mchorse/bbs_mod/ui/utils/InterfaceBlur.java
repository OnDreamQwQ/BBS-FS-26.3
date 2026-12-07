package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;

/**
 * Interface blur — DEGRADED STUB for 26.3.
 *
 * <p>The original implementation was a dual-Kawase blur (from bbs-refreshed-addon, MIT) driven by
 * {@code com.mojang.blaze3d.opengl.PostEffectPipeline/PostEffectProcessor} and
 * {@code blaze3d.platform.memory.ObjectAllocator}. Both packages are gone in 26.3 — the post-effect
 * pipeline has not been ported yet — so this class keeps its public surface and short-circuits:
 * nothing is blurred, nothing is marked, and {@link #render()} reports "not handled" so the vanilla
 * blur slot stays in charge.</p>
 *
 * <p>Behavioural effect: BBS overlays and the dashboard lose their blurred backdrop and composite
 * straight onto whatever is behind them. That is a graceful visual degradation, not a runtime
 * failure — no GL/post state is touched and no exception is thrown. Reimplementing the blur means
 * writing the pass against 26.3's post-effect pipeline; that is a rendering task, not a port fix.</p>
 */
public class InterfaceBlur
{
    /** Reset the per-frame blur bookkeeping. No state exists in the stub. */
    public static void beginFrame()
    {
        /* no-op */
    }

    /** Marks the current GUI layer as the blur boundary (drawn above it). */
    public static void apply(Batcher2D batcher)
    {
        /* no-op: the deferred GUI marker is part of the unported pipeline */
    }

    /** Marks the current GUI layer as blurred from below (drawn under it). */
    public static void applyUnder(Batcher2D batcher)
    {
        /* no-op */
    }

    /**
     * @return whether this class drew the blur itself. Always false in the stub, so the vanilla
     *         blur slot ({@code GameRenderer#renderBlur}) keeps whatever it would do on its own.
     */
    public static boolean render()
    {
        return false;
    }
}
