package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

import mchorse.bbs_mod.ui.framework.UIContext;

/**
 * One in-panel 3D preview, described well enough that the engine can draw it later.
 *
 * <p>This is the BBS2 2.3.1 shape of the feature: the UI phase does <b>not</b> render anything into a
 * framebuffer. It computes the camera ({@link UIModelRenderer#setupViewport}) and records a description of
 * what to draw, in <i>screen</i> coordinates, into {@code GuiRenderState}. The engine's picture-in-picture
 * phase then calls {@link ModelPreviewPipRenderer#prepare} for every recorded state, which renders each one
 * into an off-screen colour+depth target inside a render pass the engine opens and closes itself, and the
 * deferred GUI composites the result where the rect was recorded.</p>
 *
 * <p>That last part is the entire point of the port: the old path flushed the model into a
 * <i>shared</i> {@code FeatureRenderDispatcher} during the client tick, and the pass it left open killed the
 * next frame's glyph upload ("Close the existing render pass"). Here every render pass is owned by the
 * engine, and the only thing BBS contributes is a submit-node collector.</p>
 *
 * @param renderer the element whose model is drawn — read for {@code camera} and the grid flag, and
 *                 called back through {@link UIModelRenderer#renderModelToPip}
 * @param context  the UI context of the frame that recorded this preview (tick, transition, mouse)
 * @param lights   the editor-preview diffuse lighting UBO slice to bind while the model is collected
 * @param x0       left edge, in GUI screen coordinates
 * @param y0       top edge, in GUI screen coordinates
 * @param x1       right edge, exclusive, in GUI screen coordinates
 * @param y1       bottom edge, exclusive, in GUI screen coordinates
 * @param scissorArea the live GUI scissor when the preview was recorded (may be {@code null})
 */
public record ModelPreviewRenderState(
    UIModelRenderer renderer,
    UIContext context,
    GpuBufferSlice lights,
    int x0,
    int y0,
    int x1,
    int y1,
    ScreenRectangle scissorArea
) implements PictureInPictureRenderState
{
    /**
     * The off-screen target is sized in real pixels (the engine multiplies the rect by the GUI scale), so
     * the state itself carries no extra scaling — the camera's projection already describes the whole panel.
     */
    @Override
    public float scale()
    {
        return 1F;
    }

    /**
     * {@code ScreenArea} declares this separately from the component accessors, and the engine uses it for
     * the layer bounds. Vanilla's own helper builds it from the rect and intersects the live scissor, so a
     * preview that is half scrolled out of its panel is clipped exactly like its chrome.
     */
    @Override
    public ScreenRectangle bounds()
    {
        return PictureInPictureRenderState.getBounds(this.x0, this.y0, this.x1, this.y1, this.scissorArea);
    }
}
