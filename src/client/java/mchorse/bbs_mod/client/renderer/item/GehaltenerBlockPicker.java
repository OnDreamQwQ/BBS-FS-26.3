package mchorse.bbs_mod.client.renderer.item;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplayList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Alt-click chooses the drawn item instance, never another prop with the same model asset. */
public final class GehaltenerBlockPicker
{
    private static boolean zeichnen;
    private static final Set<String> ANGEMELDET = new HashSet<>();

    public static boolean zeichnet()
    {
        return zeichnen;
    }

    public static boolean klick(UIFilmPanel panel, UIContext context)
    {
        if (context.mouseButton != 0 || !Window.isAltPressed() || panel.getData() == null
            || panel.getController().isControlling() || panel.isFlying()
            || !panel.preview.getViewport().isInside(context) || context.hasContextMenu())
        {
            return false;
        }
        List<GehaltenerBlockBild.Bild> bilder = GehaltenerBlockBild.bilder();
        bilder.removeIf(bild -> !panel.getData().replays.getList().contains(bild.halter())
            || !ItemStack.isSameItemSameComponents(bild.stack(), GehaltenerBlockBild.hand(bild.halter(), panel.getCursor(), bild.nebenhand())));
        if (bilder.isEmpty())
        {
            return false;
        }

        try
        {
            zeichnen = true;
            GehaltenerBlockBild.Bild hit = GehaltenerBlockPickPass.treffen(panel, context, bilder);
            return hit != null && waehlen(panel, hit);
        }
        catch (RuntimeException error)
        {
            error.printStackTrace();
            UIOverlay.addOverlay(context, new UIMessageOverlayPanel(IKey.raw("Held model block"),
                IKey.raw("This held model block could not be selected. See the game log.")));
            return true;
        }
        finally
        {
            zeichnen = false;
        }
    }

    public static boolean waehlen(UIFilmPanel panel, GehaltenerBlockBild.Bild hit)
    {
        Film film = panel.getData();
        UIReplayList list = panel.replayEditor.replaysList.replays;
        GehaltenerPropDaten.Verweis link = GehaltenerPropDaten.lesen(hit.stack());
        Replay prop = GehaltenerPropDaten.ziel(film, link);
        if (prop != null && link.holder().equals(hit.halter().getId()) && link.off() == hit.nebenhand())
        {
            String legacy = "Held: " + prop.form.get().getDisplayName();
            if (prop.label.get().equals(legacy))
            {
                String name = name(film, prop.form.get(), hit.nebenhand());
                BaseValue.edit(prop.label, value -> value.set(name));
            }
            zeigen(panel, prop);
            return true;
        }
        /* bbs2-render-port: the ref hands the block to the model-block editor
         * (ui.film.replays.GehaltenerModellblock), which belongs to the editor panel layer this port
         * does not carry. The click is consumed and logged instead. */
        einmalMelden("model-block-editor");
        return false;
    }

    public static void zeigen(UIFilmPanel panel, Replay prop)
    {
        panel.replayEditor.setReplay(prop);
        panel.replayEditor.replaysList.replays.scrollToReplay(prop);
        zeigenIn(panel, prop);
    }

    public static boolean istGehalten(UIFilmPanel panel, Replay prop)
    {
        if (prop == null || prop.form.get() == null || panel.getData() == null)
        {
            return false;
        }
        String holderId = prop.form.get().anchor.get().replay;
        Replay holder = panel.getData().replays.getById(holderId);
        if (holder == null)
        {
            return false;
        }
        for (boolean off : new boolean[] {false, true})
        {
            GehaltenerPropDaten.Verweis link = GehaltenerPropDaten.lesen(GehaltenerBlockBild.hand(holder, panel.getCursor(), off));
            if (link != null && link.off() == off && link.holder().equals(holder.getId())
                && link.replay().equals(prop.getId()) && link.bone().equals(prop.form.get().anchor.get().attachment))
            {
                return true;
            }
        }
        return false;
    }

    private static void zeigenIn(mchorse.bbs_mod.ui.framework.elements.UIElement root, Replay prop)
    {
        /* bbs2-render-port: the ref reveals the replay in UIOutlinerNano, which belongs to the editor
         * panel layer this port does not carry. Nothing to reveal here. */
        for (mchorse.bbs_mod.ui.framework.elements.IUIElement element : root.getChildren())
        {
            if (element instanceof mchorse.bbs_mod.ui.framework.elements.UIElement child)
            {
                zeigenIn(child, prop);
            }
        }
    }

    public static String name(Film film, Form form, boolean nebenhand)
    {
        Set<String> belegt = new HashSet<>();
        for (Replay replay : film.replays.getList())
        {
            belegt.add(replay.getName());
        }
        String hand = nebenhand ? "Off hand " : "Main hand ";
        for (int i = 1; ; i++)
        {
            String name = hand + i + ": " + form.getDisplayName();
            if (!belegt.contains(name))
            {
                return name;
            }
        }
    }

    /** One log line per disabled editor capability, so it is visible instead of silent. */
    private static void einmalMelden(String was)
    {
        if (ANGEMELDET.add(was))
        {
            org.slf4j.LoggerFactory.getLogger("bbs2-render-port")
                .info("held-model block: {} is not wired in this render-only port", was);
        }
    }

    private GehaltenerBlockPicker()
    {}
}