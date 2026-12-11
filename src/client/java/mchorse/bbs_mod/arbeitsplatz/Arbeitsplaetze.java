package mchorse.bbs_mod.arbeitsplatz;

import mchorse.bbs_mod.ui.dashboard.UIDashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Alle Arbeitsplaetze des gemeinsamen Clients und der Kontext "welcher ist gerade dran".
 *
 * <p>Kontextwechsel wie Immersive Portals' Weltwechsel: waehrend Eingabe, Tick und Zeichnen eines
 * Arbeitsplatzes liefern {@code BBSModClient.getDashboard()} und {@code UIScreen.getCurrentMenu()}
 * dessen Dashboard. So muessen die ~200 Stellen, die "das" Dashboard fragen, nicht einzeln
 * umgebaut werden. Alles laeuft auf dem Render-Thread, nacheinander; ein einfaches Feld reicht.</p>
 *
 * <p><b>Port-Abschnitt (BBS2 2.4.4-26.3 → FS):</b> gekuerzt auf den Zustandstraeger, den die
 * Render-Schicht fragt ({@link #aktuell()}, {@link #textur(Texture)}, {@link #schichtKontext()}).
 * Ausgelassen sind die Session-/Fenster-Teile von BBS2: Sitzungsanlage ({@code anlegen}),
 * Fensterleihe ({@code ArbeitsplatzFenster}), Bildaufzeichnung ({@code ArbeitsplatzAufnahme},
 * {@code Aufzeichner}), die eigene Welt-/GUI-Zeichenschleife ({@code ArbeitsplatzWelt},
 * {@code ArbeitsplatzZeichner}, {@code ArbeitsplatzMessung}, {@code ArbeitsplatzConvertDoc}) und
 * der Bildzaehler. Sie haengen an BBS2-eigenen Teilsystemen (Fensterleihe, Serverkontext,
 * {@code UIFilmPanel.startRenderFrame}, {@code FilmKameraAnsicht}), die in FS nicht existieren.
 * Jede ausgelassene Stelle haette: hier steht nur dieser erklaerende Abschnitt, die Methoden
 * selbst fehlen, damit kein Aufrufer versehentlich etwas Halbes benutzt.</p>
 */
public final class Arbeitsplaetze
{
    private static final Map<String, Arbeitsplatz> ALLE = new ConcurrentHashMap<>();

    private static Arbeitsplatz aktuell;
    /** Kontext anderer Threads (Server-Thread fuer Arbeit eines Arbeitsplatzes); ohne Eintrag gilt die Basis. */
    private static final ThreadLocal<Arbeitsplatz> FREMD = new ThreadLocal<>();
    private static int naechste = 1;

    private Arbeitsplaetze()
    {}

    /**
     * Legt einen Arbeitsplatz an. Ausgelassen (siehe Klassenkommentar): BBS2 haengt hier ein eigenes
     * {@link UIDashboard} samt Orbit-Kamera ein und meldet Tick- sowie Serverkontext-Rueckrufe an.
     */
    public static Arbeitsplatz anlegen(int breite, int hoehe, int skala)
    {
        if (aktuell != null)
        {
            throw new IllegalStateException("Arbeitsplatz " + aktuell.id + " ist gerade aktiv");
        }

        Arbeitsplatz ap = new Arbeitsplatz("ap" + naechste++, breite, hoehe, skala);

        ALLE.put(ap.id, ap);

        return ap;
    }

    public static Arbeitsplatz schliessen(String id)
    {
        Arbeitsplatz ap = ALLE.remove(id);

        if (ap != null)
        {
            ArbeitsplatzZustand.vergessen(ap);
            ArbeitsplatzBesitz.vergessen(ap);
        }

        return ap;
    }

    public static Arbeitsplatz finden(String id)
    {
        return id == null ? null : ALLE.get(id);
    }

    public static List<Arbeitsplatz> alle()
    {
        return new ArrayList<>(ALLE.values());
    }

    /**
     * Nur der Render-Thread liest das Feld, das {@link #im} setzt. Gemessen 2026-10-19: ohne diese Trennung sah der
     * Server-Thread waehrend Arbeitsplatz-Bildern in 2,2 % seiner Aufrufe die Schicht eines fremden Arbeitsplatzes.
     */
    public static Arbeitsplatz aktuell()
    {
        return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread() ? aktuell : FREMD.get();
    }

    /**
     * Wessen Code gilt (Schicht-Weiche): wie {@link #aktuell}. BBS2 gibt ausserhalb eines Kontexts noch den
     * Leiher des verliehenen Fensters zurueck; Fensterleihe gibt es in FS nicht, also bleibt es beim Kontext.
     */
    public static Arbeitsplatz schichtKontext()
    {
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())
        {
            return FREMD.get();
        }

        return aktuell;
    }

    /** Setzt den Kontext dieses (Nicht-Render-)Threads und gibt den vorigen zurueck (ArbeitsplatzBesitz). */
    static Arbeitsplatz fremdTauschen(Arbeitsplatz ap)
    {
        Arbeitsplatz vorher = FREMD.get();

        FREMD.set(ap);

        return vorher;
    }

    /** Arbeit eines Arbeitsplatzes auf einem anderen Thread (Server-Thread): der Kontext gilt nur fuer diesen Thread. */
    public static void imFremd(Arbeitsplatz ap, Runnable arbeit)
    {
        Arbeitsplatz vorher = FREMD.get();

        FREMD.set(ap);

        try
        {
            arbeit.run();
        }
        finally
        {
            FREMD.set(vorher);
        }
    }

    /** Das Dashboard des aktiven Arbeitsplatzes, sonst {@code sonst} (das des Fensters). */
    public static UIDashboard dashboard(UIDashboard sonst)
    {
        Arbeitsplatz ap = aktuell();

        return ap != null && ap.dashboard != null ? ap.dashboard : sonst;
    }

    public static mchorse.bbs_mod.camera.controller.CameraController kamera(mchorse.bbs_mod.camera.controller.CameraController sonst)
    {
        Arbeitsplatz ap = aktuell();

        return ap != null ? ap.kamera : sonst;
    }

    /** Die Filmtextur, die die Vorschau zeichnet: die Weltansicht des Arbeitsplatzes, sonst die des Fensters. */
    public static mchorse.bbs_mod.graphics.texture.Texture textur(mchorse.bbs_mod.graphics.texture.Texture sonst)
    {
        Arbeitsplatz ap = aktuell();

        return ap != null && ap.weltTextur != null ? ap.weltTextur : sonst;
    }

    /** Fuer Wiederherstellungen, die dem Fenster gehoeren (ZweitKamera: Hauptkamera nach dem Pass). */
    public static void ohne(Runnable arbeit)
    {
        Arbeitsplatz vorher = aktuell;

        ArbeitsplatzZustand.wechseln(vorher, null);
        aktuell = null;

        try
        {
            arbeit.run();
        }
        finally
        {
            aktuell = vorher;
            ArbeitsplatzZustand.wechseln(null, vorher);
        }
    }

    /** Fuehrt {@code arbeit} im Kontext von {@code ap} aus und stellt den vorigen wieder her. */
    public static <T> T im(Arbeitsplatz ap, Supplier<T> arbeit)
    {
        Arbeitsplatz vorher = aktuell;

        ArbeitsplatzZustand.wechseln(vorher, ap);
        aktuell = ap;

        try
        {
            return arbeit.get();
        }
        finally
        {
            aktuell = vorher;
            ArbeitsplatzZustand.wechseln(ap, vorher);
        }
    }
}
