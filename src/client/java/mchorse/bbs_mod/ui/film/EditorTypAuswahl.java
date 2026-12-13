package mchorse.bbs_mod.ui.film;

import com.mcstudio.nano.NanoBausteine;
import com.mcstudio.nano.NanoDesign;
import com.mcstudio.nano.NanoFlaeche;
import com.mcstudio.nano.NanoStifte;
import com.mcstudio.nano.NanoSymbole;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

/**
 * Header widget of a film editor area: draws the editor-type button and binds its click zone.
 *
 * <p>The editor-type <em>menu</em> went away together with the camera view dock (the switcher lived
 * by the removed camera dock switcher); what remains is the button itself plus a one-time note, so
 * the header keeps its shape without pretending a switcher exists.</p>
 */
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

    /** Editor-type switching is not available in this fork; log once instead of faking a menu. */
    public static void oeffnen(UIElement owner, String id)
    {
        if (!gemeldet)
        {
            gemeldet = true;

            System.out.println("[BBS port] editor type menu removed with the camera view dock (id=" + id + ")");
        }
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
