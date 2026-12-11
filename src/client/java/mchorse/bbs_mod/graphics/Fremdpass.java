package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;

/**
 * Ist gerade ein Renderpass offen, den BBS nicht selbst geöffnet hat?
 *
 * <p>26.3 hat <b>einen</b> gemeinsamen Kommandoschreiber: {@code RenderSystem.getDevice()
 * .createCommandEncoder()} gibt immer dasselbe Feld zurueck (nachgelesen in
 * {@code FrontendGpuDevice}, der Konstruktor legt {@code encoder} einmal an). Dieser Schreiber
 * fuehrt den Schalter {@code isInRenderPass} und wirft, solange er steht, bei
 * {@code writeToBuffer} „Close the existing render pass before performing additional commands"
 * und bei {@code createRenderPass} „… before creating a new one!".</p>
 *
 * <p>Waehrend der GUI-Phase hat Vanilla seinen eigenen Pass offen; alles, was BBS dort an
 * Puffern hochlaedt oder als eigenen Pass zeichnen will, kracht deshalb. Diese Klasse ist die
 * eine Stelle, an der BBS das nachfragen kann — ohne den Rahmen (Pass-Grenzen, Flush-Punkte)
 * anzufassen.</p>
 */
public final class Fremdpass
{
    private Fremdpass()
    {}

    /** Wahr, wenn der gemeinsame Schreiber mitten in einem Pass steht. */
    public static boolean offen()
    {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        /* Nur die Frontendschicht fuehrt den Schalter; ein anderer Schreiber (backendseitig)
         * kann ihn nicht beantworten und wird als "kein Pass offen" behandelt. */
        return encoder instanceof FrontendCommandEncoder frontend && frontend.isInRenderPass();
    }

    /**
     * Wahr nur fuer einen <b>fremden GUI-Pass</b>: der gemeinsame Schreiber steht in einem Pass,
     * aber es ist nicht der Weltdurchgang.
     *
     * <p>Der Unterschied ist entscheidend: waehrend des Weltdurchgangs leiht sich BBS den
     * laufenden Pass ({@code DrawPassLease.borrowExisting} / {@code NativeDrawPassScope}) und
     * zeichnet normal — dort darf nichts uebersprungen werden. Nur in der GUI-Phase gibt es
     * keinen Pass zum Ausleihen, und dort werfen sowohl ein eigener Pass als auch ein
     * Pufferhochladen.</p>
     */
    public static boolean guiPass()
    {
        return offen() && !mchorse.bbs_mod.forms.QueueDispatch.levelPassOpen();
    }
}
