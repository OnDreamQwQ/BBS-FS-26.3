package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import net.minecraft.client.Minecraft;

/**
 * Aspect ratio of the world projection while the film preview is rendering.
 *
 * <p>Minecraft derives the world projection from the window size: {@code Camera.update()} calls
 * {@code Projection.setupPerspective()} with the window dimensions. BBS, however, renders the
 * preview into its own target sized from {@code BBSRendering.getVideoWidth()/getVideoHeight()}
 * (which the film panel sets to the preview resolution, or to the export aspect while the camera
 * editor is visible). The preview viewport in {@code UIFilmPreview.getViewport()} already uses
 * that same video aspect, so the projection has to use it too -- otherwise the world is rendered
 * with the window aspect and then drawn into a viewport with a different aspect, which shows as
 * a squashed image (most visible in the camera editor, where the export aspect is forced).</p>
 *
 * <p>Only the projection call that comes in with the window dimensions is replaced; HUD/menu
 * projections and everything outside the film editor stay untouched. The dashboard is read with
 * {@code getDashboardIfCreated()} so that this never creates a dashboard (or triggers the
 * camera-entity setup) while the world is still loading.</p>
 */
public final class PreviewProjectionAspect
{
    private PreviewProjectionAspect()
    {
    }

    /**
     * Replacement projection size, or {@code null} when vanilla's width/height should stay.
     * The two parameters arrive separately (one call per modified argument, the other is 0),
     * so the comparison against the current values is intentionally left to the caller-free
     * check below and the full pair is returned for both calls.
     *
     * @param width  width argument of the projection call, or 0 while probing the height
     * @param height height argument of the projection call, or 0 while probing the width
     * @return {@code {width, height}} of the preview target, or {@code null}
     */
    public static float[] size(float width, float height)
    {
        /* Only while the film editor has its fake window size armed. UIFilmPanel sets it in
         * enterEditing() and clears it in leaveEditing(); after the dashboard has been closed the
         * current panel pointer survives, so the panel check alone would also hijack the regular
         * game projection outside the editor. */
        if (!BBSRendering.isCustomSize())
        {
            return null;
        }

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

        if (dashboard == null || !(dashboard.panels.panel instanceof UIFilmPanel panel))
        {
            return null;
        }

        if (panel.getController() == null)
        {
            return null;
        }

        Minecraft mc = Minecraft.getInstance();
        float windowWidth = mc.getWindow().getWidth();
        float windowHeight = mc.getWindow().getHeight();

        /* Keep HUD/menu projections alone: the world projection is the one that receives the
         * window size. */
        if ((width > 0F && Math.abs(width - windowWidth) > 1F)
            || (height > 0F && Math.abs(height - windowHeight) > 1F))
        {
            return null;
        }

        int videoWidth = BBSRendering.getVideoWidth();
        int videoHeight = BBSRendering.getVideoHeight();

        if (videoWidth < 2 || videoHeight < 2)
        {
            return null;
        }

        return new float[] {videoWidth, videoHeight};
    }
}
