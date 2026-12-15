package mchorse.bbs_mod.graphics.gui;

import java.util.List;

import mchorse.bbs_mod.graphics.BBSRenderCommand;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

/**
 * The engine-facing description of one BBS GUI 3D surface (a model preview in a panel, a form panel
 * thumbnail, ...).
 *
 * <p>Port of BBS2 2.3.1's {@code mchorse.bbs_mod.graphics.gui.BBSGuiRenderState}. It carries nothing but
 * the recorded draw list and the screen-space rectangle it belongs to: the BBS render context fills
 * {@code meshes} during the GUI phase, the engine hands the same object back to
 * {@link BBSGuiRenderer} while it composes the picture-in-picture pass, and that renderer replays the
 * list into its own offscreen target. No GPU state travels through the record, which is what keeps the
 * description cheap and frame-local.</p>
 *
 * @param meshes      recorded BBS draw commands, in draw order
 * @param x0          left edge, GUI units
 * @param y0          top edge, GUI units
 * @param x1          right edge, GUI units
 * @param y1          bottom edge, GUI units
 * @param scissorArea clip to intersect with, or {@code null}
 * @param color       tint, or {@code -1} for none
 */
public record BBSGuiRenderState(List<? extends BBSRenderCommand> meshes, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea, int color) implements PictureInPictureRenderState
{
    public BBSGuiRenderState(List<? extends BBSRenderCommand> meshes, int x0, int y0, int x1, int y1, ScreenRectangle scissorArea)
    {
        this(meshes, x0, y0, x1, y1, scissorArea, -1);
    }

    public BBSGuiRenderState
    {
        /* The list is produced by the GUI phase and read again later in the frame; a defensive copy keeps a
         * caller that clears or reuses its buffer from mutating a state the engine still has to draw. */
        meshes = List.copyOf(meshes);
    }

    @Override
    public float scale()
    {
        return 1F;
    }

    @Override
    public ScreenRectangle bounds()
    {
        return PictureInPictureRenderState.getBounds(this.x0, this.y0, this.x1, this.y1, this.scissorArea);
    }
}
