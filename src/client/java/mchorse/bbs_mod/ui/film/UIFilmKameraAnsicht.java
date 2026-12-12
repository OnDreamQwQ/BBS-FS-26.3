package mchorse.bbs_mod.ui.film;

import com.mojang.blaze3d.pipeline.TextureTarget;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * The dock panel of {@link FilmKameraAnsicht}: the film camera's picture, letterboxed with the film's
 * aspect on black, and a "Camera" label as in Blender's camera view.
 */
public class UIFilmKameraAnsicht extends UIElement
{
    private static boolean gemeldet;

    @Override
    public void render(UIContext context)
    {
        int x = this.area.x;
        int y = this.area.y;
        int w = this.area.w;
        int h = this.area.h;
        EditorTypAuswahl.kameraKopf(context, this);
        y += 26;
        h = Math.max(1, h - 26);
        float skala = (float) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();

        context.batcher.box(x, y, x + w, y + h, Colors.A100);
        FilmKameraAnsicht.gesehen(Math.round(w * skala), Math.round(h * skala));

        TextureTarget ziel = FilmKameraAnsicht.ziel();

        if (FilmKameraAnsicht.kaputt())
        {
            context.batcher.textCard("Camera view failed (see log)", x + 6, y + 6);
        }
        else if (ziel != null && ziel.getColorTextureView() != null)
        {
            /* Ref blits the target through Batcher2D's TextureSetup overload, which needs the
             * GUI-side render state this fork still lacks (its Batcher2D only knows Identifier and
             * raw-GL-id paths, both gone in 26.3). The letterbox and the header stay; the picture
             * gap is logged once and tracked in docs/BBS2-TIMELINE-PLAN.md (section 4.2). */
            if (!gemeldet)
            {
                gemeldet = true;

                System.out.println("[BBS port] camera view picture disabled (needs Batcher2D TextureSetup blit)");
            }
        }

        super.render(context);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        return EditorTypAuswahl.kameraKlick(context, this)
            || context.mouseButton < 3 && this.area.isInside(context);
    }
}
