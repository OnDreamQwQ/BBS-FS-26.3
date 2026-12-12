package mchorse.bbs_mod.ui.film;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.UIKeys;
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

    /* Tier 2 (docs/BBS2-TIMELINE-PLAN.md): selection, horizontal clip drag, context menu. */
    private final List<Treffer> treffer = new ArrayList<>();
    private Clip gewaehlt;
    private Clip zug;
    private int zugStartX;
    private int zugStartTick;
    private Clips zugHalter;

    /** One drawn clip bar: hit area plus the value list that owns the clip. */
    private record Treffer(int x1, int x2, int y1, int y2, Clip clip, Clips halter) {}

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
        this.treffer.clear();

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
        Clips halter = this.halter(zeile);

        for (Clip clip : zeile.clips)
        {
            int versatz = clip == this.zug ? this.zugVersatz(breite, context) : 0;
            int von = clip.tick.get() + versatz;
            int bis = von + clip.duration.get();
            int x1 = x + (int) ((long) von * breite / TICK_SPAN);
            int x2 = x + (int) ((long) bis * breite / TICK_SPAN);

            if (x2 <= x1)
            {
                x2 = x1 + 1;
            }

            x2 = Math.min(x2, x + breite);
            x1 = Math.max(x, Math.min(x1, x2 - 1));

            boolean gewaehlt = clip == this.gewaehlt;
            int farbe = gewaehlt ? Colors.WHITE : Colors.A100;

            context.batcher.box(x1, y + 2, x2, y + 2 + hoehe, farbe);

            if (gewaehlt)
            {
                /* 1px outline by hand: the selection must stay readable on the A100 fill. */
                context.batcher.box(x1, y + 2, x2, y + 3, Colors.LIGHTEST_GRAY);
                context.batcher.box(x1, y + 1 + hoehe, x2, y + 2 + hoehe, Colors.LIGHTEST_GRAY);
            }

            this.treffer.add(new Treffer(x1, x2, y + 2, y + 2 + hoehe, clip, halter));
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
        int x = this.area.x + 4 + zeile.ebene * INDENT;

        /* The fold chevron owns the 9px block left of a group's label. */
        if (!zeile.klappe.isEmpty() && context.mouseX < x + 9)
        {
            boolean offen = !Boolean.TRUE.equals(this.offen.get(zeile.klappe));

            this.offen.put(zeile.klappe, offen);
            this.rebuild();

            return true;
        }

        Treffer treffer = this.hit(context.mouseX, context.mouseY);

        if (treffer == null)
        {
            return false;
        }

        this.gewaehlt = treffer.clip;

        if (context.mouseButton == 1)
        {
            this.menue(context);

            return true;
        }

        if (context.mouseButton == 0 && treffer.halter != null)
        {
            /* Drag starts here; the tick is written once on release (see beenden). */
            this.zug = treffer.clip;
            this.zugHalter = treffer.halter;
            this.zugStartX = context.mouseX;
            this.zugStartTick = treffer.clip.tick.get();
        }

        return true;
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.zug == null)
        {
            return false;
        }

        this.beenden(context);

        return true;
    }

    /** Current drag offset in ticks (0 when not dragging that clip). */
    private int zugVersatz(int breite, UIContext context)
    {
        return (int) ((long) (context.mouseX - this.zugStartX) * TICK_SPAN / breite);
    }

    /**
     * Ends a drag and writes the tick ONCE: a write per frame would bury the undo history under
     * a hundred steps of the same gesture. {@code ValueInt.set} is what journals the change, so
     * undo/redo picks it up unchanged; markLastUndoNoMerging keeps later drags separate.
     */
    private void beenden(UIContext context)
    {
        Clip clip = this.zug;
        int start = this.zugStartTick;
        int breite = this.breiteFuer(clip);
        int versatz = breite <= 0 ? 0 : (int) ((long) (context.mouseX - this.zugStartX) * TICK_SPAN / breite);

        this.zug = null;
        this.zugHalter = null;

        int tick = Math.max(0, start + versatz);

        if (clip == null || tick == clip.tick.get())
        {
            return;
        }

        if (this.panel.getUndoHandler() != null)
        {
            this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
        }

        clip.tick.set(tick);
        this.rebuild();
    }

    private int breiteFuer(Clip clip)
    {
        for (Treffer treffer : this.treffer)
        {
            if (treffer.clip == clip)
            {
                return Math.max(1, this.area.ex() - (this.area.x + this.area.w / 2 + 34) - 4);
            }
        }

        return Math.max(1, this.area.ex() - (this.area.x + this.area.w / 2 + 34) - 4);
    }

    private Treffer hit(int mouseX, int mouseY)
    {
        for (Treffer treffer : this.treffer)
        {
            if (mouseX >= treffer.x1 && mouseX < treffer.x2 && mouseY >= treffer.y1 && mouseY < treffer.y2)
            {
                return treffer;
            }
        }

        return null;
    }

    private Clips halter(ZeitleisteSpuren.Zeile zeile)
    {
        if (zeile.replay != null && zeile.clips.stream().anyMatch((c) -> zeile.replay.actions.getClips(Clip.class).contains(c)))
        {
            return zeile.replay.actions;
        }

        return this.panel.getFilm() == null ? null : this.panel.getFilm().camera;
    }

    private void menue(UIContext context)
    {
        context.replaceContextMenu((add) ->
        {
            add.icon(MenuVerb.COPY, this::kopieren).label(UIKeys.GENERAL_COPY);
            add.icon(MenuVerb.REMOVE, this::entfernen).label(UIKeys.GENERAL_REMOVE);
        });
    }

    private void kopieren()
    {
        Clip clip = this.gewaehlt;

        if (clip == null)
        {
            return;
        }

        Clips halter = this.halterFuer(clip);

        if (halter == null)
        {
            return;
        }

        if (this.panel.getUndoHandler() != null)
        {
            this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
        }

        Clip kopie = clip.copy();

        kopie.tick.set(clip.tick.get() + clip.duration.get());
        halter.addClip(kopie);
        this.gewaehlt = kopie;
        this.rebuild();
    }

    private void entfernen()
    {
        Clip clip = this.gewaehlt;

        if (clip == null)
        {
            return;
        }

        Clips halter = this.halterFuer(clip);

        if (halter == null)
        {
            return;
        }

        if (this.panel.getUndoHandler() != null)
        {
            this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
        }

        halter.remove(clip);
        this.gewaehlt = null;
        this.rebuild();
    }

    private Clips halterFuer(Clip clip)
    {
        for (Treffer treffer : this.treffer)
        {
            if (treffer.clip == clip)
            {
                return treffer.halter;
            }
        }

        return null;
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
