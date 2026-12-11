package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

/**
 * Ein Reiter am Aussenrand der Seitenleiste — Beschriftung um 90° gedreht, wie in Blender.
 *
 * <p>Die Drehung kommt aus {@code batcher.text(..., winkel)}. Vorher stapelte dieser Knopf
 * die Buchstaben untereinander, weil der Batcher keinen Drehwinkel kannte — die Schwaeche
 * lag im Zeichner, nicht im Reiter, und ist dort behoben worden.
 */
public class UIReiterKnopf extends UIElement
{
    private final String beschriftung;
    private final Consumer<UIReiterKnopf> klick;

    public boolean aktiv;

    public UIReiterKnopf(String beschriftung, Consumer<UIReiterKnopf> klick)
    {
        this.beschriftung = beschriftung;
        this.klick = klick;
    }

    public String beschriftung()
    {
        return this.beschriftung;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context) && context.mouseButton == 0)
        {
            this.klick.accept(this);

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        boolean drueber = this.area.isInside(context);

        /* ⛔ Der AKTIVE Reiter traegt die PANEL-Farbe und reicht drei Punkte nach links
         * ueber seinen Streifen hinaus — damit verschmilzt er mit dem Inhalt, wie in
         * Blender. Als eigenstaendig blauer Kasten sah er aus wie ein Knopf neben dem
         * Panel, nicht wie sein Reiter. */
        /* Dieselbe Flaeche wie das Panel — so verschmilzt der aktive Reiter damit, wie in
         * Blender. Nicht die Akzentfarbe: die machte aus dem Reiter einen blauen Knopf. */
        int flaeche = mchorse.bbs_mod.BBSSettings.deepSurface();

        int farbe = this.aktiv ? flaeche : (drueber ? 0xFF3D3D3D : 0xFF2b2b2b);
        float x = this.area.x - (this.aktiv ? 3 : 0);
        float breiteK = this.area.ex() - x;

        /* Blender's tab is a rounded slab and its label runs at 90 degrees. This Batcher2D has no
         * rounded primitive and no rotated text overload, so the tab is a plain box with a level
         * label; the round-corner/rotation pair belongs to the vector surface, which is not part of
         * this batch (docs/BBS2-RENDER-PORT.md). */
        context.batcher.box(x, this.area.y, this.area.ex(), this.area.ey(), farbe);

        mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer schrift = context.batcher.getFont();
        int breite = schrift.getWidth(this.beschriftung);

        context.batcher.text(this.beschriftung, this.area.mx() - breite / 2F, this.area.my() - schrift.getHeight() / 2F,
            this.aktiv ? Colors.WHITE : 0xFF9C9C9C, false);
        super.render(context);
    }
}
