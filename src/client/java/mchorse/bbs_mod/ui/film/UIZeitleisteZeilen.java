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
    private final ZeitleisteZweig zweig = new ZeitleisteZweig();

    private List<ZeitleisteSpuren.Zeile> zeilen = List.of();
    private int scroll;

    /* Tier 2 (docs/BBS2-TIMELINE-PLAN.md): selection, horizontal clip drag, context menu. */
    private final List<Treffer> treffer = new ArrayList<>();
    private final List<Clip> auswahl = new ArrayList<>();
    private final Map<Clip, Integer> zugStartTicks = new HashMap<>();
    private Clip gewaehlt;
    private Clip zug;
    private int zugStartX;
    private int zugStartTick;
    private int zugBreite;
    private Clips zugHalter;
    private int zugZeile = -1;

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

        this.zeilen = ZeitleisteSpuren.bauen(this.panel.getFilm(), gewaehlt, this.zweig.klappen(), false);

        for (ZeitleisteSpuren.Zeile zeile : this.zeilen)
        {
            if (!zeile.klappe.isEmpty())
            {
                zeile.auf = !this.zweig.istEingeklappt(zeile.klappe);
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

        boolean sichtbar = this.zweig.istSichtbar(zeile.name);

        context.batcher.text(this.zweig.beschriftung(zeile.name), x, y + 3, sichtbar ? farbe : Colors.GRAY);
        context.batcher.text(sichtbar ? "\u25C9" : "\u25CB", this.area.x + textBreite - 16, y + 3, sichtbar ? Colors.LIGHTEST_GRAY : Colors.GRAY);

        if (!zeile.zaehler.isEmpty())
        {
            context.batcher.text(zeile.zaehler, this.area.x + textBreite, y + 3, Colors.GRAY);
        }

        if (sichtbar)
        {
            this.clips(context, zeile, y, this.area.x + textBreite + 34);
        }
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

            boolean gewaehlt = this.auswahl.contains(clip);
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

        /* The eye marker sits just left of the counter column and owns a 12px block. */
        if (context.mouseX >= this.area.x + this.area.w / 2 - 18 && context.mouseX < this.area.x + this.area.w / 2 - 6)
        {
            this.zweig.sichtbarkeitUmschalten(zeile.name);
            this.rebuild();

            return true;
        }

        /* The fold chevron owns the 9px block left of a group's label. */
        if (!zeile.klappe.isEmpty() && context.mouseX < x + 9)
        {
            this.zweig.umschalten(zeile.klappe);
            this.rebuild();

            return true;
        }

        Treffer treffer = this.hit(context.mouseX, context.mouseY);

        if (treffer == null)
        {
            return false;
        }

        boolean shift = net.minecraft.client.Minecraft.getInstance().hasShiftDown();

        if (shift)
        {
            if (this.auswahl.contains(treffer.clip))
            {
                this.auswahl.remove(treffer.clip);
            }
            else
            {
                this.auswahl.add(treffer.clip);
            }
        }
        else if (!this.auswahl.contains(treffer.clip))
        {
            this.auswahl.clear();
            this.auswahl.add(treffer.clip);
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
            this.zugBreite = Math.max(1, this.area.ex() - (this.area.x + this.area.w / 2 + 34) - 4);
            this.zugZeile = this.zeileUnter(context.mouseY);
            this.zugStartTicks.clear();

            for (Clip gewaehlt : this.auswahl)
            {
                this.zugStartTicks.put(gewaehlt, gewaehlt.tick.get());
            }

            this.zugStartTicks.put(treffer.clip, this.zugStartTick);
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
     * Ends a drag and writes the result ONCE per clip: writing per frame would bury the undo
     * history under a hundred steps of the same gesture. Every write goes through the value
     * system (that is what journals it) and is preceded by markLastUndoNoMerging so two
     * gestures never merge.
     */
    private void beenden(UIContext context)
    {
        Clip clip = this.zug;
        Clips halter = this.zugHalter;
        int breite = Math.max(1, this.zugBreite);
        int versatz = this.zug == null ? 0 : (int) ((long) (context.mouseX - this.zugStartX) * TICK_SPAN / breite);

        this.zug = null;
        this.zugHalter = null;

        if (clip == null || halter == null)
        {
            this.zugStartTicks.clear();

            return;
        }

        if (!net.minecraft.client.Minecraft.getInstance().hasShiftDown())
        {
            versatz = this.snap(halter, this.zugStartTick, clip.duration.get(), versatz, breite);
        }

        int tick = Math.max(0, this.zugStartTick + versatz);

        for (Clip gewaehlt : this.auswahl)
        {
            Integer start = this.zugStartTicks.get(gewaehlt);

            if (start == null)
            {
                continue;
            }

            int neu = Math.max(0, start + versatz);

            if (neu == gewaehlt.tick.get())
            {
                continue;
            }

            this.markieren();

            gewaehlt.tick.set(neu);
        }

        /* Cross-row: only inside the same clip list (same replay's actions or the camera strips),
         * only when the drop row carries a clip of that list, and the new row becomes the layer. */
        int ziel = this.zeileUnter(context.mouseY);

        if (ziel >= 0 && ziel != this.zugZeile)
        {
            ZeitleisteSpuren.Zeile zeile = this.zeilen.get(ziel);
            int layer = this.layerVon(zeile, halter);

            if (layer >= 0 && clip.layer.get() != layer)
            {
                this.markieren();

                clip.layer.set(layer);
            }
        }

        this.zugStartTicks.clear();
        this.rebuild();
    }

    private void markieren()
    {
        if (this.panel.getUndoHandler() != null)
        {
            this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
        }
    }

    private int zeileUnter(int mouseY)
    {
        int index = (mouseY - this.area.y) / ROW_HEIGHT + this.scroll;

        return index < 0 || index >= this.zeilen.size() ? -1 : index;
    }

    /** Layer of a row, provided the row belongs to the dragged clip list (else -1). */
    private int layerVon(ZeitleisteSpuren.Zeile zeile, Clips halter)
    {
        for (Clip clip : zeile.clips)
        {
            if (this.halter(zeile) == halter)
            {
                return clip.layer.get();
            }
        }

        return -1;
    }

    /**
     * Nearest snap point within 6 px: other clips' start/end in the same list, tick 0, and the
     * keyframe positions of this replay. Snapping only moves the drop position, never the data
     * model - the caller still writes one tick per clip.
     */
    private int snap(Clips halter, int startTick, int dauer, int versatz, int breite)
    {
        double ticksJePixel = TICK_SPAN / (double) breite;
        float schwelle = (float) (6 * ticksJePixel);
        int bester = versatz;
        float besteDistanz = schwelle;
        List<Float> punkte = new ArrayList<>();

        punkte.add(0F);

        for (Clip anderer : halter.getClips(Clip.class))
        {
            punkte.add((float) anderer.tick.get());
            punkte.add((float) (anderer.tick.get() + anderer.duration.get()));
        }

        for (ZeitleisteSpuren.Zeile zeile : this.zeilen)
        {
            for (mchorse.bbs_mod.utils.keyframes.KeyframeChannel<?> kanal : zeile.kanaele)
            {
                for (mchorse.bbs_mod.utils.keyframes.Keyframe<?> keyframe : kanal.getKeyframes())
                {
                    punkte.add(keyframe.getTick());
                }
            }
        }

        for (float punkt : punkte)
        {
            float dStart = Math.abs((startTick + versatz) - punkt);

            if (dStart < besteDistanz)
            {
                besteDistanz = dStart;
                bester = Math.round(punkt - startTick);
            }

            float dEnde = Math.abs((startTick + versatz + dauer) - punkt);

            if (dEnde < besteDistanz)
            {
                besteDistanz = dEnde;
                bester = Math.round(punkt - dauer - startTick);
            }
        }

        return bester;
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

        Clip kopie = this.zweig.kopieren(clip);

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
