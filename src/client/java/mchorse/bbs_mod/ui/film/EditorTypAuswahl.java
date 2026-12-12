package mchorse.bbs_mod.ui.film;

import com.mcstudio.nano.NanoBausteine;
import com.mcstudio.nano.NanoDesign;
import com.mcstudio.nano.NanoFlaeche;
import com.mcstudio.nano.NanoStifte;
import com.mcstudio.nano.NanoSymbole;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

/** The area chooses its editor; camera preview is a real choice, not a global Window toggle. */
public final class EditorTypAuswahl
{
    private static boolean gemeldet;

    private EditorTypAuswahl()
    {}

    public static float kopf(long vg, int breite, float k, String symbol, NanoFlaeche f, UIElement owner, String id)
    {
        float x = NanoBausteine.kopfzeile(vg, breite, k, symbol);
        binden(f, owner, id, k);
        return x;
    }

    public static void nano(long vg, NanoFlaeche f, UIElement owner, String id, String symbol, float k)
    {
        float x = knopfX(f, id, k);
        NanoStifte.widget(vg, x, 3F * k, 30F * k, 20F * k, 4F * k, NanoDesign.WIDGET, k);
        NanoSymbole.symbol(vg, symbol, x + 9F * k, 13F * k, NanoDesign.TXT, k);
        NanoSymbole.pfeilAb(vg, x + 23F * k, 13F * k, NanoDesign.TXT_DIM, k * 0.8F);
        binden(f, owner, id, k);
    }

    private static float knopfX(NanoFlaeche f, String id, float k)
    {
        return "preview".equals(id) ? Math.max(6F * k, f.area.w * f.skala() - 43F * k) : 6F * k;
    }

    private static void binden(NanoFlaeche f, UIElement owner, String id, float k)
    {
        f.zone("editor-type", knopfX(f, id, k), 2F * k, 37F * k, 22F * k,
            new Oeffnen(owner, id), "Editor type", "");
    }

    /**
     * The reference opens an editor-type menu here and, for the camera entry, re-docks the panel
     * through FilmKameraDock and switches the timeline mode through UIZeitleisteNano. Both of those
     * belong to the timeline/dock round, which is not ported yet, so the switch is disabled rather
     * than faked: the chrome still draws, the menu does nothing, and the reason is logged once.
     */
    public static void oeffnen(UIElement owner, String id)
    {
        if (!gemeldet)
        {
            gemeldet = true;

            System.out.println("[BBS port] editor type switch disabled (needs FilmKameraDock/UIZeitleisteNano)");
        }
    }

    public static void kameraKopf(UIContext context, UIElement owner)
    {
        int x = owner.area.x;
        int y = owner.area.y;
        context.batcher.box(x, y, owner.area.ex(), y + 26, BBSSettings.chromeSurface());
        context.batcher.icon(Icons.CAMERA, Colors.WHITE, x + 15, y + 13, 0.5F, 0.5F);
        context.batcher.textShadow("\u25BE", x + 29, y + 7, Colors.WHITE);
        context.batcher.textShadow("Camera View", x + 46, y + 7, Colors.WHITE);
    }

    public static boolean kameraKlick(UIContext context, UIElement owner)
    {
        if (context.mouseButton == 0 && owner.area.isInside(context)
            && context.mouseX < owner.area.x + 43 && context.mouseY < owner.area.y + 26)
        {
            oeffnen(owner, "cameraView");
            return true;
        }

        return false;
    }

    private static String titel(String id)
    {
        return switch (id)
        {
            case "main" -> "Timeline";
            case "replayProps" -> "Properties";
            case "replaysList" -> "Outliner";
            default -> "3D Viewport";
        };
    }

    private static Icon icon(String id)
    {
        return switch (id)
        {
            case "main" -> Icons.FILM;
            case "replayProps" -> Icons.PROPERTIES;
            case "replaysList" -> Icons.LIST;
            default -> Icons.VIDEO_CAMERA;
        };
    }

    private record Oeffnen(UIElement owner, String id) implements Runnable
    {
        @Override
        public void run()
        {
            oeffnen(this.owner, this.id);
        }
    }

}
