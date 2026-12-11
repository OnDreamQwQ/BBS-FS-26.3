package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pufferhochladeladungen, die waehrend eines fremden Renderpasses anfallen.
 *
 * <p>Regel (bewusst eng gehalten): ist {@link Fremdpass#offen()} <b>falsch</b>, wird sofort
 * synchron geschrieben und {@link #schreiben} meldet {@code true} — der Aufrufer zeichnet
 * normal. Nur wenn ein fremder Pass offen ist, wird die Ladung geparkt und {@code false}
 * gemeldet, damit der Aufrufer diesen einen Zug ueberspringt, statt eine Ausnahme zu kassieren.
 * Es gibt also keinen Zustand, in dem dieses Tor dauerhaft parkt: ohne offenen Pass wird jedes
 * {@link #schreiben} sofort ausgefuehrt.</p>
 *
 * <p>Geleert wird an einem sicheren Punkt ({@link #abarbeiten()}). Steht dort immer noch ein
 * fremder Pass (der sichere Punkt war falsch gewaehlt), wird <b>einmal</b>
 * {@code [BBS upload] drain blocked at <Aufrufer>} protokolliert und die betroffenen Ladungen
 * werden verworfen — ein GPU-Pufferleck ist deutlich schwerer zu finden als ein fehlender
 * Upload in einem Frame.</p>
 */
public final class AnhaengendeUploads
{
    private static final Logger LOGGER = LoggerFactory.getLogger("BBS/uploads");
    private static final List<Ladung> ausstehend = new ArrayList<>();
    private static final Set<String> gemeldet = new HashSet<>();

    private AnhaengendeUploads()
    {}

    private static final class Ladung
    {
        private final GpuBufferSlice slice;
        private final byte[] daten;
        private final String aufrufer;

        private Ladung(GpuBufferSlice slice, byte[] daten, String aufrufer)
        {
            this.slice = slice;
            this.daten = daten;
            this.aufrufer = aufrufer;
        }
    }

    /**
     * Schreibt sofort, wenn kein fremder Pass offen ist. Sonst wird die Ladung geparkt.
     *
     * @return {@code true}, wenn geschrieben wurde (der Aufrufer darf zeichnen);
     *         {@code false}, wenn die Ladung geparkt wurde (diesen Zug ueberspringen)
     */
    public static boolean schreiben(GpuBufferSlice slice, ByteBuffer daten, String aufrufer)
    {
        if (!Fremdpass.offen())
        {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(slice, daten);

            return true;
        }

        /* Kopieren: der Aufrufer gibt seinen Puffer im finally frei (MemoryUtil.memFree). */
        ByteBuffer quelle = daten.duplicate();
        byte[] kopie = new byte[quelle.remaining()];

        quelle.get(kopie);

        ausstehend.add(new Ladung(slice, kopie, aufrufer));

        return false;
    }

    /** Ob etwas geparkt ist (nur fuer Anzeige/Diagnose). */
    public static boolean ausstehend()
    {
        return !ausstehend.isEmpty();
    }

    /**
     * Sicherer Punkt: alles nachholen, was waehrend eines fremden Passes angefallen ist.
     * Darf nur aufgerufen werden, wenn kein fremder Pass offen ist — sonst wird verworfen.
     */
    public static void abarbeiten()
    {
        if (ausstehend.isEmpty())
        {
            return;
        }

        if (Fremdpass.offen())
        {
            for (Ladung ladung : ausstehend)
            {
                if (gemeldet.add(ladung.aufrufer))
                {
                    LOGGER.warn("[BBS upload] drain blocked at " + ladung.aufrufer
                        + " - dropping the parked uploads instead of growing without bound");
                }
            }

            ausstehend.clear();

            return;
        }

        for (Ladung ladung : ausstehend)
        {
            try
            {
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ladung.slice, ByteBuffer.wrap(ladung.daten));
            }
            catch (RuntimeException fehler)
            {
                /* Der Puffer kann zwischen Parken und Leeren geschlossen worden sein (BOBJ-Paletten
                 * werden am Frame-Ende freigegeben). Ein toter Puffer darf den sicheren Punkt nicht
                 * mitnehmen, sonst reisst ein einziger Upload die ganze Weltwiedergabe mit. */
                if (gemeldet.add(ladung.aufrufer + "#closed"))
                {
                    LOGGER.warn("[BBS upload] parked upload at " + ladung.aufrufer
                        + " could not be replayed and was dropped: " + fehler);
                }
            }
        }

        ausstehend.clear();
    }
}
