package mchorse.bbs_mod.ui.forms.editors.utils;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4f;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Standbild;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UISkala;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.vorschau.VorschauModellZustand;

public class UIFormRenderer extends UIModelRenderer
{
    public Form form;

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        /* Rank the model as a picture-in-picture instead of drawing it immediately.
         *
         * The immediate draw lands BEFORE the whole GUI (26.3 collects the interface first and
         * composites afterwards), so the panel background covers it. The queued crop is blitted
         * INSIDE the GUI stream, i.e. after the background. Proven on the ground grid first.
         *
         * The pose and the projection are copied: the element keeps moving its stack, and the
         * camera is drawn from in the same frame. */
        /* Camera-only view (camera.view * translate(-camera.pos) * transform()), NOT the live
         * GUI pose: that one now only places the finished texture (via the live rectangle
         * below), while the model itself is drawn around the texture's own centre. */
        Matrix4f pose = new Matrix4f(this.createCameraStack().last().pose());
        /* Live rectangle, pushed through the current GUI pose: scroll shift and panel zoom
         * included. The static area*rest version left scrolled previews standing at their
         * unscrolled cell while the model wandered off inside with the scroll. */
        ScreenRectangle flaeche = UISkala.nachMinecraft(this.area, context);
        ScreenRectangle sichtbar = UISkala.sichtbar(flaeche, this.area, context);

        if (sichtbar == null)
        {
            return;
        }

        context.batcher.bildImBild(new VorschauModellZustand(
            this.form, this.entity, this.camera,
            new Matrix4f(this.camera.projection), pose,
            /* Freeze-frame: 0 instead of the real transition, so the drawer does not interpolate
             * between two poses while the tick stands still. */
            Standbild.uebergang(context.getTransition()),
            flaeche.left(), flaeche.top(), flaeche.right(), flaeche.bottom(),
            sichtbar, flaeche));
    }
}
