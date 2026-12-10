package mchorse.bbs_mod.graphics;

/**
 * Single switch for the off-screen preview's mesh replay.
 *
 * <p>{@code true} replays the captured meshes through the engine's {@code FeatureRenderDispatcher}.
 * That was actively harmful on 26.3: the dispatcher keeps ONE reusable {@code PreparedFrame}, a
 * failure while preparing it (a missing vertex element, a pipeline without DynamicTransforms) left
 * the command encoder thinking a pass was still open, and the following frame's GUI extraction then
 * threw "Close the existing render pass before performing additional commands" whenever a glyph had
 * to be baked. Crash on a preview became crash on opening any screen.</p>
 *
 * <p>Kept as a field rather than deleted so the immediate renderer can be swapped in and measured
 * against the old path without re-plumbing call sites.</p>
 */
public final class PreviewFlush
{
    public static boolean ENABLED = false;

    public static boolean reported;
}
