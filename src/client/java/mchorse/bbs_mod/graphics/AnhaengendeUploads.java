package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

import java.nio.ByteBuffer;

/**
 * Pufferhochladungen, die waehrend eines offenen Renderpasses anfallen.
 *
 * <p>⚠️ Kein Warten, kein Nachholen, keine Schlange (2026-12-12). Die fruehere Fassung hat
 * Ladungen geparkt und an einem „sicheren Punkt“ nachgeholt; genau dieser Punkt lag im
 * Filmeditor mitten im offenen Pass und riss den Renderthread mit
 * ({@code EXCEPTION_ACCESS_VIOLATION} in atio6axx ueber {@code nglNamedBufferSubData}
 * aus {@code AnhaengendeUploads.abarbeiten()}).</p>
 *
 * <p>ref loest das an genau einer Stelle, ohne jede Buchhaltung:
 * {@code BOBJPaletteBuffer.java:53} fragt {@code encoder.isInRenderPass()} und
 * <b>ueberspringt</b> den Upload, statt ihn zu merken. Ein Zug weniger in diesem Bild ist
 * billiger als ein GPU-Puffer, der nie mehr geleert wird — und als ein Absturz ohnehin.</p>
 *
 * <p>{@link #schreiben} meldet deshalb {@code false}, wenn gerade ein fremder Pass offen ist;
 * der Aufrufer ueberspringt dann diesen einen Zug. Ohne offenen Pass wird synchron
 * geschrieben.</p>
 */
public final class AnhaengendeUploads
{
    private AnhaengendeUploads()
    {}

    /**
     * Schreibt sofort, wenn kein fremder Pass offen ist; sonst {@code false} (Zug ueberspringen).
     *
     * @return {@code true}, wenn geschrieben wurde (der Aufrufer darf zeichnen);
     *         {@code false}, wenn dieser Zug uebersprungen werden muss
     */
    public static boolean schreiben(GpuBufferSlice slice, ByteBuffer daten, String aufrufer)
    {
        if (Fremdpass.offen())
        {
            return false;
        }

        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(slice, daten);

        return true;
    }
}
