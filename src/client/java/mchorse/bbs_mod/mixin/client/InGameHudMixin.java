package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.DeltaTracker;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class InGameHudMixin
{
    /**
     * 26.3 deleted {@code Gui#render(GuiGraphicsExtractor, DeltaTracker)} and replaced the immediate
     * HUD draw with state extraction ({@code extractRenderState}) feeding {@code Hud}, which the GUI
     * renderer replays later. Cancelling extraction is the equivalent of cancelling the old render:
     * no HUD elements are collected for this frame.
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V", at = @At("HEAD"), cancellable = true)
    public void render(DeltaTracker tickCounter, boolean bl, boolean bl2, CallbackInfo info)
    {
        ICameraController current = BBSModClient.getCameraController().getCurrent();

        /* The cancellation must NEVER run while a Screen is current: in 26.3 Gui#extractRenderState
         * is the single entry that also extracts the active screen (that is why the dashboard went
         * completely blank -- not even its background -- once hudHiddenByMenu was set on open, and
         * why no UIScreen#extractRenderState call appeared in the log at all). Vanilla already
         * suppresses the HUD while a screen is up, so the menu case needs no cancellation. */
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() != null)
        {
            /* ⛔ DER SCREEN-GUARD GILT NUR FUER DAS ABBRECHEN, NICHT FUER DAS FUELLEN (2026-12-13).
             * ref fuellt die Vorschau aus SpielRendererLogik.vorGuiZeichnen() -- ein Weg, der
             * nicht davon abhaengt, ob gerade ein HUD extrahiert wird. Solange das Fuellen hier
             * hinter dem Guard stand, lief es im Film-Editor NIE: dort ist immer ein Screen offen,
             * also kam kein einziger [BBS fill]-Treffer, und die Vorschau blieb eine leere Textur. */
            if (net.minecraft.client.Minecraft.getInstance().level != null)
            {
                if (BBSRendering.isCustomSize())
                {
                    BBSRendering.fuellen();
                }

                /* The film editor keeps a screen open for the whole session, so the world-mode tail
                 * (abschliessen) never runs here and the "after next export frame" action parked by
                 * the record button was never executed — clicking "Record video" did nothing. */
                BBSRendering.runPendingExportResolutionAction();
            }

            return;
        }

        if (current instanceof PlayCameraController || BBSRendering.hudHiddenByMenu)
        {
            BBSRendering.onRenderBeforeScreen();

            info.cancel();
        }
    }

    /* Capturing here used to run at the extractor's RETURN. On 26.3 that is still inside the recording phase:
     * the interface is composited later by GuiRenderer.render(), so the target this sampled belonged to the
     * previous frame - the film preview then showed the panel inside itself. The capture now sits immediately
     * before the composite (GameRendererMixin#bbs$beforeInterfaceComposite). */
}