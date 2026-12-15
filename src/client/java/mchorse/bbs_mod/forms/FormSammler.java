package mchorse.bbs_mod.forms;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.Zeichenziel;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Der Sammler, in den Formen gerade ihre Zeichenauftraege einreichen.
 *
 * <h2>Warum es ihn gibt</h2>
 *
 * <p>In 26.2 zeichnet niemand mehr sofort: man reicht einen Auftrag bei einem
 * {@link SubmitNodeCollector} ein, und der Bildgraph zeichnet ihn spaeter in der richtigen
 * Reihenfolge. Der Sammler kommt vom Weltdurchgang ganz oben; BBS' Form-Renderer brauchen
 * ihn ganz unten.
 *
 * <p>Dieselbe Bruecke wie {@code PickZiel} und {@code Zeichenbereich}, aus demselben Grund:
 * das Ding als Parameter durch jede Form-Renderer-Signatur zu reichen waere richtig, aber
 * es sind ein Dutzend Ketten, und der Port haette dann eine Baustelle mehr statt einer
 * weniger.
 *
 * <h2>⚠️ Die Oberflaechen-Wege haben KEINEN Sammler</h2>
 *
 * <p>{@code renderInUI} zeichnet eine Form in ein Bedienelement, nicht in die Welt -- dort
 * laeuft kein Weltdurchgang und es gibt nichts einzureichen. Diese Wege muessen ihren
 * eigenen Durchgang oeffnen (siehe SofortZeichner/GehaltenesNetz) oder, fuer ganze
 * Vanilla-Szenen, ueber Mojangs PictureInPicture gehen.
 *
 * <p>Darum wirft {@link #pflicht()} statt {@code null} zurueckzugeben: ein Form-Renderer,
 * der im UI-Weg nach dem Weltsammler greift, bekommt eine klare Meldung und keine
 * Nullzeiger-Ausnahme funfzehn Zeilen spaeter.
 */
public final class FormSammler
{
    private static SubmitNodeCollector aktiv;

    /**
     * True while {@link #aktiv} is the world collector registered during AFTER_SOLID_FEATURES
     * (BBSModClient). That frame's phases were already drained by the engine's prepareFrame, so a
     * submission made into it now is only picked up NEXT frame, with the pose of this frame
     * (→ the "wrong copy drifts when the camera turns" report). QueueDispatch is the same-frame
     * storage for that phase. Keep this false for COLLECT_SUBMITS and for every explicit
     * mitSammler/mitEigenemSammler collector: those are either prepared later or executed at once.
     */
    private static boolean spaet;

    /* -------------------------------------------------------------------------------------
     * Per-frame duplicate-submission guard.
     *
     * Two independent paths can submit the same form into the same collector within one
     * frame: the item's special renderer (GunItemRenderer/ModelBlockItemRenderer through
     * mitSammler) and the generic item-form path (ItemFormRenderer.render3D). Before
     * f9b2173 only one of them actually reached the executing collector, so the duplicate
     * was invisible; once both did, the same quad got submitted twice with its own pipeline
     * state and the surface flickered (the "gun texture flicker" report).
     *
     * Scope is the collector instance, which 26.3 creates per pass: when a different
     * collector arrives the set is cleared, so nothing is ever suppressed ACROSS frames -
     * a cross-frame guard would make forms disappear every other frame. Only an exact
     * (form instance, transform matrix) repeat inside one collector is dropped; the same
     * form at a different transform is a different submission and is always drawn.
     * ------------------------------------------------------------------------------------- */
    private static SubmitNodeCollector dedupSammler;
    private static long dedupFrame = -1L;
    private static final java.util.Set<Long> dedupSet = new java.util.HashSet<>();
    private static int dedupMeldungen;

    /**
     * Whether this (form, transform) pair has not been submitted into {@code sammler} yet.
     * True means "draw it", false means "an identical submission already went in".
     */
    public static boolean darfZeichnen(SubmitNodeCollector sammler, mchorse.bbs_mod.forms.forms.Form form,
        org.joml.Matrix4f matrix)
    {
        if (sammler == null || form == null)
        {
            return true;
        }

        /* The guard is per FRAME, not per collector instance: the engine's collector object is
         * reused across frames, so a key added in one frame stayed in the set and suppressed the
         * very first submission of every later frame (measured 2026-12-14: with the per-instance
         * reset the gun's dedup answered false on all 120 calls/s, so the collected path never
         * ran). Frame time comes from Minecraft#getFrameTimeNs, stable within one frame. */
        long frame = Minecraft.getInstance().getFrameTimeNs();

        if (sammler != dedupSammler || frame != dedupFrame)
        {
            dedupSammler = sammler;
            dedupFrame = frame;
            dedupSet.clear();
        }

        long key = ((long) System.identityHashCode(form) << 32) ^ matrixHash(matrix);

        if (dedupSet.add(key))
        {
            return true;
        }

        if (dedupMeldungen < 8)
        {
            dedupMeldungen++;
            System.out.println("[BBS dedup] form=" + form.getClass().getSimpleName() + " hash=" + Long.toHexString(key));
        }

        return false;
    }

    private static long matrixHash(org.joml.Matrix4f m)
    {
        if (m == null)
        {
            return 0L;
        }

        long h = 1125899906842597L;

        h = h * 31 + Float.floatToIntBits(m.m00());
        h = h * 31 + Float.floatToIntBits(m.m01());
        h = h * 31 + Float.floatToIntBits(m.m02());
        h = h * 31 + Float.floatToIntBits(m.m03());
        h = h * 31 + Float.floatToIntBits(m.m10());
        h = h * 31 + Float.floatToIntBits(m.m11());
        h = h * 31 + Float.floatToIntBits(m.m12());
        h = h * 31 + Float.floatToIntBits(m.m13());
        h = h * 31 + Float.floatToIntBits(m.m20());
        h = h * 31 + Float.floatToIntBits(m.m21());
        h = h * 31 + Float.floatToIntBits(m.m22());
        h = h * 31 + Float.floatToIntBits(m.m23());
        h = h * 31 + Float.floatToIntBits(m.m30());
        h = h * 31 + Float.floatToIntBits(m.m31());
        h = h * 31 + Float.floatToIntBits(m.m32());
        h = h * 31 + Float.floatToIntBits(m.m33());

        return h;
    }

    public static void anmelden(SubmitNodeCollector sammler)
    {
        aktiv = sammler;
        spaet = false;
    }

    /**
     * Registers the AFTER_SOLID_FEATURES world collector and marks it as late (next-frame) for
     * {@link FormTranslucentQueue#sammlung()}. Callers must pair it with {@link #abmelden()} in a
     * finally block.
     */
    public static void anmeldenSpaet(SubmitNodeCollector sammler)
    {
        aktiv = sammler;
        spaet = true;
    }

    public static void abmelden()
    {
        aktiv = null;
        spaet = false;
    }

    /** Der angemeldete Sammler, oder {@code null} ausserhalb eines Weltdurchgangs. */
    public static SubmitNodeCollector aktiv()
    {
        return aktiv;
    }

    /** Whether the registered collector is the late AFTER_SOLID_FEATURES world collector. */
    public static boolean spaet()
    {
        return spaet;
    }

    /**
     * Fuehrt {@code zeichnen} mit einem EIGENEN Sammler aus und laesst ihn danach zeichnen.
     *
     * <h2>Der Weg, den Vanilla selbst geht</h2>
     *
     * <p>Genau so loest 26.2 dieselbe Aufgabe fuer seine eigenen Vorschaubilder in
     * Bedienoberflaechen (Spielermodell im Inventar, Bannertisch, Buchmodell). Der Ablauf
     * steht in {@code PictureInPictureRenderer.prepare} und besteht aus drei Schritten:
     *
     * <ol>
     *   <li>einen frischen {@link SubmitNodeStorage} anlegen,</li>
     *   <li>die Geometrie dort EINREICHEN,</li>
     *   <li>{@code FeatureRenderDispatcher.renderAllFeatures(storage)} rufen -- das ist der
     *       Schritt, der aus eingereichten Auftraegen ein Bild macht.</li>
     * </ol>
     *
     * <p>Nachgelesen in Vanillas Bytecode, nicht erfunden: ohne den dritten Schritt sammelt
     * man Auftraege, die niemand ausfuehrt, und das Bedienelement bleibt leer -- ein stiller
     * Fehler ohne jede Meldung.
     *
     * <p>⚠️ Der vorherige Sammler wird gemerkt und wiederhergestellt. Ohne das risse ein
     * Vorschaubild, das waehrend eines Weltdurchgangs gezeichnet wird, dem Weltdurchgang
     * seinen Sammler weg.
     *
     * <p>⚠️ {@code renderAllFeatures} laeuft NACH dem Wiederherstellen, aber mit dem eigenen
     * Sammler als Argument -- es zeichnet also genau das, was in diesem Abschnitt eingereicht
     * wurde, und nichts sonst.
     */
    public static void mitEigenemSammler(Runnable zeichnen)
    {
        SubmitNodeStorage eigener = new SubmitNodeStorage();
        SubmitNodeCollector vorheriger = aktiv;
        boolean vorherigerSpaet = spaet;

        aktiv = eigener;
        spaet = false;

        try
        {
            zeichnen.run();
        }
        finally
        {
            aktiv = vorheriger;
            spaet = vorherigerSpaet;
        }

        zeichnenLassen(eigener);
    }

    /**
     * Zeichnet mit einem BEREITS VORHANDENEN Sammler und stellt den vorherigen wieder her.
     *
     * <p>Unterschied zu {@link #mitEigenemSammler(Runnable)}: dort wird ein frischer Sammler
     * angelegt und am Ende selbst ausgefuehrt. Hier ist der richtige Sammler schon da — er
     * kommt als Parameter aus Vanillas Zeichenweg — und wird nur fuer die Dauer des Abschnitts
     * angemeldet. Ausgefuehrt wird er von dem, dem er gehoert.
     *
     * <p>⛔ WOFUER DAS GEBRAUCHT WIRD (2026-08-10, halbe nacht gekostet). Der FormSammler wurde
     * nur in den beiden {@code LevelRenderEvents} angemeldet (BBSModClient) — also im Film-Weg
     * von BBS. Ein ACTOR-Replay laeuft aber nicht darueber: es ist eine echte {@code
     * ActorEntity}, die VANILLA rendert, ueber {@code LevelRenderer.submitEntities}. Dort war
     * kein Sammler angemeldet, und {@code ModelFormRenderer.renderArmor} griff per {@link
     * #pflicht()} danach:
     *
     *     IllegalStateException: Kein Sammler angemeldet.
     *
     * Diese Exception verschwand in einem leeren {@code catch} in FormUtilsClient.render, der
     * dazugehoerige {@code popPose()} wurde nie erreicht, und ein Bild spaeter starb das Spiel
     * an {@code LevelRenderer.checkPoseStack} — "Pose stack not empty", mit einem Stapelabzug
     * ohne eine einzige BBS-Zeile darin. Betroffen waren NUR Actors, weil nur sie Ruestung
     * zeichnen.
     *
     * <p>⚠️ Verschachtelungssicher wie oben: der vorherige Sammler wird gemerkt, nicht
     * ueberschrieben. {@code abmelden()} waere hier falsch — es setzt hart auf {@code null} und
     * risse einem umschliessenden Weltdurchgang seinen Sammler weg.
     */
    public static void mitSammler(SubmitNodeCollector sammler, Runnable zeichnen)
    {
        SubmitNodeCollector vorheriger = aktiv;
        boolean vorherigerSpaet = spaet;

        aktiv = sammler;
        spaet = false;

        try
        {
            zeichnen.run();
        }
        finally
        {
            aktiv = vorheriger;
            spaet = vorherigerSpaet;
        }
    }

    /**
     * Laesst den eingereichten Stapel zeichnen.
     *
     * <p>⚠️ Hier werden die Ziel-Umleitungen NICHT angefasst, und das ist Absicht. Ein
     * Versuch, sie zu setzen, stand hier zwischenzeitlich -- er half nicht, weil der
     * Fehler, den er beheben sollte, aus dem WELTdurchgang kam und nicht von hier
     * (LevelRenderer.render, nicht dieser Aufruf). Die Ursache lag in
     * {@code BBSRendering.reassignFramebuffer}, das nur die Farbe umlenkte und die Tiefe
     * stehen liess. Dokumentiert, damit niemand denselben Umweg noch einmal geht.
     */
    private static void zeichnenLassen(SubmitNodeStorage eigener)
    {
        zielMelden();

        /* ⛔ HIER GEHOERT DAS LICHT HIN — UND ES FEHLTE (2026-08-11, vom Nutzer gemeldet).
         * FormRenderer#renderUI traegt seit dem Port den Hinweis, das Licht werde "jetzt in
         * FormSammler.zeichnenLassen" gesetzt. Es wurde nie gesetzt: die Miniaturen zeichneten
         * mit dem Licht, das der GUI-Durchgang gerade gebunden hatte. Gemessen an der
         * Formen-Palette gegen 1.21.1 (gleiche Ansicht): Lorenwagen Helligkeit 164 statt 188,
         * die flache Platte daneben fast schwarz. Keine Ausnahme, kein Log — nur zu dunkel.
         *
         * ansichtLoeschen() zuerst: ohne das erbt die Palette die Umlaufkamera der zuletzt
         * gezeichneten Modellvorschau. Ohne Kamera liefert UiLicht die festen Richtungen
         * (0,1,-0.2) und (-0.85,0.85,1) — woertlich die aus 1.21.1s FormRenderer:58.
         *
         * ⚠️ Sichern und zuruecksetzen ist Pflicht: nach diesem Aufruf zeichnet der
         * GUI-Durchgang weiter, und ein haengengebliebener Lichtblock faerbt alles Folgende. */
        com.mojang.renderpearl.api.buffers.GpuBufferSlice gesichertesLicht =
            com.mojang.blaze3d.systems.RenderSystem.getShaderLights();

        mchorse.bbs_mod.graphics.UiLicht.ansichtLoeschen();
        mchorse.bbs_mod.graphics.UiLicht.setzen();

        try
        {
            FeatureRenderDispatcher dispatcher = Minecraft.getInstance().gameRenderer.featureRenderDispatcher();
            RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            GpuTextureView color = Zeichenziel.eigenes() ? Zeichenziel.farbe()
                : BBSRendering.outputColorTextureOverride != null
                    ? BBSRendering.outputColorTextureOverride : target.getColorTextureView();
            GpuTextureView depth = Zeichenziel.eigenes() ? Zeichenziel.tiefe()
                : BBSRendering.outputColorTextureOverride != null
                    ? BBSRendering.outputDepthTextureOverride : target.getDepthTextureView();

            try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(eigener);
                RenderPass pass = depth == null
                    ? mchorse.bbs_mod.graphics.PassGuard.encoder().createRenderPass(
                        () -> "bbs-form-preview", color, Optional.empty())
                    : mchorse.bbs_mod.graphics.PassGuard.encoder().createRenderPass(
                        () -> "bbs-form-preview", color, Optional.empty(), depth, OptionalDouble.empty()))
            {
                RenderSystem.bindDefaultUniforms(pass);
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }
        }
        finally
        {
            com.mojang.blaze3d.systems.RenderSystem.setShaderLights(gesichertesLicht);
        }
    }

    /**
     * Meldet EINMAL, gegen welche Masse hier tatsaechlich gezeichnet wird.
     *
     * <p>Die Fehlermeldung nennt nur die Zahlen, nicht ihre Herkunft ("Is 854x480 expected
     * 2560x1440"). Solange nicht feststeht, WELCHE Flaeche welche Groesse hat, waere jeder
     * Fix geraten -- und ein Ziel, das man nicht gemessen hat, ist ein Ziel, das man nicht
     * kennt. Die Zeile faellt weg, sobald die Ursache steht.
     */
    private static boolean zielGemeldet;

    private static void zielMelden()
    {
        if (zielGemeldet)
        {
            return;
        }

        zielGemeldet = true;

        try
        {
            com.mojang.blaze3d.pipeline.RenderTarget haupt =
                Minecraft.getInstance().gameRenderer.mainRenderTarget();

            System.err.println("[ziel] hauptziel farbe="
                + haupt.getColorTexture().getWidth(0) + "x" + haupt.getColorTexture().getHeight(0)
                + " tiefe=" + (haupt.getDepthTexture() == null ? "KEINE"
                    : haupt.getDepthTexture().getWidth(0) + "x" + haupt.getDepthTexture().getHeight(0))
                + " | fenster=" + Minecraft.getInstance().getWindow().getWidth()
                + "x" + Minecraft.getInstance().getWindow().getHeight()
                + " | umleitung farbe=" + (BBSRendering.outputColorTextureOverride == null ? "keine" : "gesetzt")
                + " tiefe=" + (BBSRendering.outputDepthTextureOverride == null ? "keine" : "gesetzt"));
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    /**
     * For passes outside the world pass that must not draw submissions, e.g. picking in the GUI pass: item, block,
     * mob and label forms reach for {@link #pflicht()} and threw "Kein Sammler angemeldet" (measured 2026-10-19,
     * Alt-picking a model with an item attachment). Vanilla pipelines would write colors, not pick indices, into
     * the stencil buffer anyway, so the submissions are discarded. Inside a world pass nothing changes.
     */
    public static void mitWegwerfSammler(Runnable zeichnen)
    {
        if (aktiv != null)
        {
            zeichnen.run();

            return;
        }

        mitSammler(new SubmitNodeStorage(), zeichnen);
    }

    public static SubmitNodeCollector pflicht()
    {
        if (aktiv == null)
        {
            throw new IllegalStateException(
                "Kein Sammler angemeldet. Formen koennen nur WAEHREND eines Weltdurchgangs "
                + "einreichen; die Oberflaechen-Wege (renderInUI) muessen einen eigenen "
                + "Durchgang oeffnen statt nach dem Weltsammler zu greifen.");
        }

        return aktiv;
    }

    private FormSammler()
    {}
}
