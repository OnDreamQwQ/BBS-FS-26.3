package mchorse.bbs_mod.ui.film;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Track-tree browser for the film timeline: the rows come from {@link ZeitleisteSpuren#bauen},
 * which derives them from the same {@code Replay}/{@code Clips} the old chronogram uses. Nothing
 * here owns data - this panel only draws indent, fold chevrons, counters and clip bars, and it
 * remembers which groups are open.
 *
 * <p>Tier 1 of docs/BBS2-TIMELINE-PLAN.md: read-only rows. Editing stays in the old timeline until
 * the later tiers land; {@code BBSSettings.editorZeitleisteBaum} decides whether this panel is
 * mounted at all, so the old chronogram is always one switch away.</p>
 */
public class UIZeitleisteZeilen extends UIElement
{
    private static final int ROW_HEIGHT = 14;
    private static final int INDENT = 12;
    private static final int TICK_SPAN = 240;

    private final UIFilmPanel panel;
    private final Map<String, Boolean> offen = new HashMap<>();

    private List<ZeitleisteSpuren.Zeile> zeilen = List.of();
    private int scroll;

    public UIZeitleisteZeilen(UIFilmPanel panel)
    {
        this.panel = panel;
        this.rebuild();
    }

    private void rebuild()
    {
        Replay gewaehlt = this.panel.replayEditor.getReplay();

        this.zeilen = ZeitleisteSpuren.bauen(this.panel.getFilm(), gewaehlt, this.offen, false);

        for (ZeitleisteSpuren.Zeile zeile : this.zeilen)
        {
            if (!zeile.klappe.isEmpty())
            {
                zeile.auf = Boolean.TRUE.equals(this.offen.get(zeile.klappe));
            }
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, Colors.A50);

        if (this.zeilen.isEmpty())
        {
            context.batcher.textCard("No tracks (open a replay)", this.area.x + 6, this.area.y + 6);

            return;
        }

        int sichtbar = Math.max(1, this.area.h / ROW_HEIGHT);
        int von = Math.max(0, Math.min(this.scroll, this.zeilen.size() - 1));

        for (int i = 0; i < sichtbar && von + i < this.zeilen.size(); i++)
        {
            this.zeile(context, this.zeilen.get(von + i), this.area.y + i * ROW_HEIGHT, i);
        }
    }

    private void zeile(UIContext context, ZeitleisteSpuren.Zeile zeile, int y, int index)
    {
        int x = this.area.x + 4 + zeile.ebene * INDENT;
        int farbe = zeile.ebene == 0 ? Colors.WHITE : (zeile.ebene == 1 ? Colors.LIGHTEST_GRAY : Colors.GRAY);
        int textBreite = this.area.w / 2;

        if (index % 2 == 1)
        {
            context.batcher.box(this.area.x, y, this.area.ex(), y + ROW_HEIGHT, Colors.A25);
        }

        if (!zeile.klappe.isEmpty())
        {
            context.batcher.text(zeile.auf ? "\u25BE" : "\u25B8", x, y + 3, Colors.LIGHTEST_GRAY);
            x += 9;
        }

        context.batcher.text(zeile.name, x, y + 3, farbe);

        if (!zeile.zaehler.isEmpty())
        {
            context.batcher.text(zeile.zaehler, this.area.x + textBreite, y + 3, Colors.GRAY);
        }

        this.clips(context, zeile, y, this.area.x + textBreite + 34);
    }

    /** Clip bars are pure decoration in this tier - the old timeline stays the place to edit them. */
    private void clips(UIContext context, ZeitleisteSpuren.Zeile zeile, int y, int x)
    {
        if (zeile.clips.isEmpty())
        {
            return;
        }

        int breite = Math.max(1, this.area.ex() - x - 4);
        int hoehe = ROW_HEIGHT - 4;

        for (Clip clip : zeile.clips)
        {
            int von = clip.tick.get();
            int bis = von + clip.duration.get();
            int x1 = x + (int) ((long) von * breite / TICK_SPAN);
            int x2 = x + (int) ((long) bis * breite / TICK_SPAN);

            if (x2 <= x1)
            {
                x2 = x1 + 1;
            }

            context.batcher.box(x1, y + 2, Math.min(x2, x + breite), y + 2 + hoehe, Colors.A100);
        }
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context) || this.zeilen.isEmpty())
        {
            return false;
        }

        int index = (context.mouseY - this.area.y) / ROW_HEIGHT + this.scroll;

        if (index < 0 || index >= this.zeilen.size())
        {
            return false;
        }

        ZeitleisteSpuren.Zeile zeile = this.zeilen.get(index);

        if (zeile.klappe.isEmpty())
        {
            return false;
        }

        boolean offen = !Boolean.TRUE.equals(this.offen.get(zeile.klappe));

        this.offen.put(zeile.klappe, offen);
        this.rebuild();

        return true;
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        int sichtbar = Math.max(1, this.area.h / ROW_HEIGHT);
        int max = Math.max(0, this.zeilen.size() - sichtbar);
        int delta = (int) Math.signum(context.mouseWheel);

        this.scroll = Math.max(0, Math.min(max, this.scroll - delta));

        return true;
    }
}
