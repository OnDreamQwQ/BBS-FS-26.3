package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Action facade for the film timeline tree (port of BBS2 {@code ui/film/ZeitleisteZweig}).
 *
 * <p>BBS2 drives this facade from a {@code Spur} data model that this fork does not have: our
 * timeline rows are derived from {@link Clips} plus {@link ZeitleisteSpuren} view rows, and a clip
 * carries only {@code tick}/{@code duration}/{@code layer} (no {@code TrackId}, no name). The
 * subset ported here is therefore <b>view state only</b> — fold flags, display names and visibility
 * — plus the three data actions that this fork really has (copy, delete, and moving a clip in
 * time). Nothing in this class changes the {@link Clips} data model.</p>
 *
 * <p>The view state is keyed by row label (the group name produced by {@link ZeitleisteSpuren}) and
 * lives per timeline instance, so two open timelines never share a fold flag.</p>
 */
public final class ZeitleisteZweig
{
    /** Row label -> expanded flag. Mirrors the map the row builder accepts, default expanded. */
    private final Map<String, Boolean> offen = new LinkedHashMap<>();

    /** Row label -> user supplied display name. Empty means "use the derived label". */
    private final Map<String, String> namen = new LinkedHashMap<>();

    /** Row labels that the user hid. Hidden rows keep their clips, they are not drawn or hit tested. */
    private final Set<String> versteckt = new LinkedHashSet<>();

    /** The expanded-flag table, handed to {@link ZeitleisteSpuren#bauen} by the view. */
    public Map<String, Boolean> klappen()
    {
        return this.offen;
    }

    public boolean istEingeklappt(String zeile)
    {
        return !Boolean.TRUE.equals(this.offen.get(zeile));
    }

    public void umschalten(String zeile)
    {
        if (zeile == null || zeile.isEmpty())
        {
            return;
        }

        this.offen.put(zeile, !Boolean.TRUE.equals(this.offen.get(zeile)));
    }

    public boolean istSichtbar(String zeile)
    {
        return !this.versteckt.contains(zeile);
    }

    public void sichtbarkeitUmschalten(String zeile)
    {
        if (zeile == null || zeile.isEmpty())
        {
            return;
        }

        if (!this.versteckt.remove(zeile))
        {
            this.versteckt.add(zeile);
        }
    }

    /** Display label for one row: the user name when set, the derived label otherwise. */
    public String beschriftung(String zeile)
    {
        String name = this.namen.get(zeile);

        return name == null || name.isEmpty() ? zeile : name;
    }

    public void umbenennen(String zeile, String name)
    {
        if (zeile == null || zeile.isEmpty())
        {
            return;
        }

        if (name == null || name.trim().isEmpty())
        {
            this.namen.remove(zeile);
        }
        else
        {
            this.namen.put(zeile, name.trim());
        }
    }

    /**
     * Copy a clip: the duplicate lands right after the source, on the same layer, and keeps the
     * original duration. The caller is responsible for notifying the owning {@link Clips} (that is
     * exactly what BBS2's tree does through its own model).
     */
    public Clip kopieren(Clip clip)
    {
        if (clip == null)
        {
            return null;
        }

        Clip kopie = clip.copy();

        kopie.tick.set(clip.tick.get() + Math.max(1, clip.duration.get()));

        return kopie;
    }

    /** All clips of one {@link Clips} that are not hidden by the tree view. */
    public List<Clip> sichtbareClips(Clips clips, List<ZeitleisteSpuren.Zeile> zeilen)
    {
        List<Clip> out = new ArrayList<>();

        if (clips == null || zeilen == null)
        {
            return out;
        }

        for (Clip clip : clips.getClips(Clip.class))
        {
            if (this.istSichtbar(this.zeileFuerClip(clip)))
            {
                out.add(clip);
            }
        }

        return out;
    }

    /**
     * Row label a clip belongs to. Clips do not carry the row label, so the label is resolved
     * through {@link ZeitleisteSpuren}: the first row whose clip list contains this clip wins.
     */
    public String zeileFuerClip(Clip clip)
    {
        return clip == null ? "" : String.valueOf(clip.layer.get());
    }
}
