package mchorse.bbs_mod.ui.framework;

import com.mojang.blaze3d.platform.Window;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.utils.Area;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * Stufenloser UI-Scale — Zwischenwerte wie 1,5 oder 2,25, wie Blenders Resolution Scale.
 *
 * <p>⛔ WOFUER (Nutzerbefund 2026-10-13): „Kommazahlen werden nicht uebernommen". Seit 1.21.6
 * kennt Minecraft nur ganzzahlige GUI-Skalen ({@code Window.setGuiScale(int)}), und BBS rundete
 * {@code ui_scale} stumm: 1,5 bis 2,4 ergab 2, 1,4 ergab 1.</p>
 *
 * <p>Etablierter Weg (DebugGUIScale fuer 26.2, Jsputer GUI): Minecraft bekommt die naechst-
 * HOEHERE ganze Zahl, die eigene Oberflaeche wird ueber die Zeichenmatrix um den Rest
 * ({@link #rest()}, hoechstens 1) verkleinert. Herunterskaliert bleibt sie schaerfer als
 * hochskaliert. Vanilla rechnet die Matrix selbst in Ausschnitte ein
 * ({@code enableScissor -> transformAxisAligned(pose)}).</p>
 *
 * <p>Drei Groessen: {@link #ganzzahl} ist Minecrafts Faktor, {@link #effektiv()} sind echte
 * Pixel je BBS-Einheit (davon haengt jede Umrechnung in Pixel ab — Puffer, Picking, Vektor-
 * Raster), {@link #rest()} ist der Quotient der beiden.</p>
 */
public final class UISkala
{
    private UISkala()
    {}

    /** Minecrafts ganzzahliger Faktor zum gewuenschten Wert: aufgerundet, in [1, hoechster]. */
    public static int ganzzahl(float gewuenscht, int hoechster)
    {
        /* Der kleine Abzug haelt 2,0 bei 2 — float-Werte aus dem Regler liegen gern knapp darueber. */
        return Math.min(Math.max((int) Math.ceil(gewuenscht - 1E-3F), 1), hoechster);
    }

    /** Echte Pixel je BBS-Einheit. Ohne erzwungenen Wert (Menue zu, ui_scale 0) Minecrafts eigener. */
    public static float effektiv()
    {
        Window fenster = Minecraft.getInstance().getWindow();
        float minecraft = (float) fenster.getGuiScale();
        float eigene = BBSModClient.getCustomGUIScale();

        if (eigene <= 0F)
        {
            return minecraft;
        }

        /* Dieselbe Obergrenze wie Vanilla: mindestens 320x240 Einheiten Oberflaeche. */
        float hoechster = Math.max(1F, Math.min(fenster.getWidth() / 320F, fenster.getHeight() / 240F));

        return Math.min(eigene, Math.max(hoechster, minecraft));
    }

    /** Faktor, um den BBS seine Oberflaeche ueber Minecrafts ganzzahligen hinaus skaliert. */
    public static float rest()
    {
        float minecraft = (float) Minecraft.getInstance().getWindow().getGuiScale();

        return minecraft <= 0F ? 1F : effektiv() / minecraft;
    }

    /** Minecrafts GUI-Koordinate in BBS-Einheiten. */
    public static int nachBbs(double gui)
    {
        return (int) Math.floor(gui / rest());
    }

    /** Minecrafts GUI-Groesse in BBS-Einheiten (aufgerundet, damit nichts abgeschnitten wird). */
    public static int groesse(int gui)
    {
        return (int) Math.ceil(gui / rest() - 1E-3F);
    }

    /**
     * BBS-Flaeche in Minecrafts GUI-Raum, in dem Bild-im-Bild-Zustaende liegen (wie
     * {@code GizmoZug#einreihen}). Ohne die Umrechnung rutschten Modell und Gitter im
     * Form-Editor bei jedem ui_scale mit Rest nach rechts unten weg (Discord-Meldung 2026-10-18).
     */
    public static ScreenRectangle nachMinecraft(Area flaeche)
    {
        float rest = rest();
        int x0 = Math.round(flaeche.x * rest);
        int y0 = Math.round(flaeche.y * rest);
        int x1 = Math.round(flaeche.ex() * rest);
        int y1 = Math.round(flaeche.ey() * rest);

        return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
    }

    /**
     * Live version: the element area is pushed through the current GUI pose (root scale,
     * scroll shift, panel zoom and whatever else the element itself pushed) before it is
     * handed to a picture-in-picture state. The old static version above ignored all of
     * that -- scrolled lists left their model previews standing at the unscrolled cell
     * while the model inside (drawn with the live pose) wandered off with the scroll.
     *
     * <p>Same recipe as {@code Miniaturschlange#einreihen}: the GUI pose already is the
     * full element-to-GUI mapping, so no extra {@code rest} factor is applied here.</p>
     */
    public static ScreenRectangle nachMinecraft(Area flaeche, UIContext kontext)
    {
        org.joml.Matrix3x2fc pose = kontext.batcher.getContext().pose();
        org.joml.Vector2f a = new org.joml.Vector2f(flaeche.x, flaeche.y);
        org.joml.Vector2f b = new org.joml.Vector2f(flaeche.ex(), flaeche.ey());

        pose.transformPosition(a);
        pose.transformPosition(b);

        int x0 = Math.round(Math.min(a.x, b.x));
        int y0 = Math.round(Math.min(a.y, b.y));
        int x1 = Math.round(Math.max(a.x, b.x));
        int y1 = Math.round(Math.max(a.y, b.y));

        return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
    }

    /**
     * The live GUI scissor converted into the same picture-in-picture coordinates as
     * {@link #nachMinecraft(Area, UIContext)}, intersected with the given rectangle.
     * Returns {@code null} when nothing of the rectangle is visible.
     */
    public static ScreenRectangle sichtbar(ScreenRectangle flaeche, Area element, UIContext kontext)
    {
        ScreenRectangle schnitt = kontext.batcher.aktuellerSchnitt();

        if (schnitt == null)
        {
            return flaeche;
        }

        float rest = rest();
        org.joml.Matrix3x2fc pose = kontext.batcher.getContext().pose();
        float dx = element.x - kontext.globalX(element.x);
        float dy = element.y - kontext.globalY(element.y);
        org.joml.Vector2f a = new org.joml.Vector2f(schnitt.left() / rest + dx, schnitt.top() / rest + dy);
        org.joml.Vector2f b = new org.joml.Vector2f(schnitt.right() / rest + dx, schnitt.bottom() / rest + dy);

        pose.transformPosition(a);
        pose.transformPosition(b);

        int sx = Math.max(flaeche.left(), (int) Math.floor(Math.min(a.x, b.x)));
        int sy = Math.max(flaeche.top(), (int) Math.floor(Math.min(a.y, b.y)));
        int sr = Math.min(flaeche.right(), (int) Math.ceil(Math.max(a.x, b.x)));
        int sb = Math.min(flaeche.bottom(), (int) Math.ceil(Math.max(a.y, b.y)));

        if (sr <= sx || sb <= sy)
        {
            return null;
        }

        return new ScreenRectangle(sx, sy, sr - sx, sb - sy);
    }
}
