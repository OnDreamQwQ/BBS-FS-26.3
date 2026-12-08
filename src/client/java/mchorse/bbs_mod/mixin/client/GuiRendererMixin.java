package mchorse.bbs_mod.mixin.client;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.render.special.BbsFormGuiElementRenderer;
import mchorse.bbs_mod.ui.utils.InterfaceBlur;
import net.minecraft.client.Minecraft;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;

import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.navigation.ScreenRectangle;
/**
 * Inject BBS's own {@link SpecialGuiElementRenderer} into the otherwise-CLOSED special-element registry.
 * Vanilla freezes the {@code List<PictureInPictureRenderer<?>>} constructor argument into an ImmutableMap
 * keyed by {@code getElementClass()} ({@code GuiRenderer.<init>}), with no Fabric hook. We widen the
 * (immutable) {@code List.of(...)} into a mutable copy at HEAD of the constructor and append our renderer,
 * built from the shared {@code VertexConsumerProvider.Immediate} — the same instance vanilla passes to every
 * built-in renderer (GameRenderer uses {@code buffers.getEntityVertexConsumers()}; we fetch the identical
 * object via {@code client.getBufferBuilders().getEntityVertexConsumers()}).
 */
@Mixin(GuiRenderer.class)
public class GuiRendererMixin
{
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static List<PictureInPictureRenderer<?>> bbs$addBbsRenderers(List<PictureInPictureRenderer<?>> original)
    {
        return original;
    }

    /**
     * How much of the framebuffer one GUI unit covers, while BBS's UI is on screen.
     *
     * <p>Vanilla asks the window for an {@code int} here — the two places below are where that rounding
     * would otherwise undo BBS's fractional ui_scale: the projection decides how many GUI units the
     * screen is wide, the scissor decides where a clipped element's edges land in pixels. They have to
     * agree with the scaled size {@code WindowMixin} wrote, or the interface is laid out at one scale
     * and drawn at another.</p>
     *
     * @return the fractional scale, or 0 when BBS is not driving it (leave vanilla alone).
     */
    private static float bbs$scale()
    {
        return BBSModClient.getCustomGUIScale() > 0F ? BBSModClient.getGUIScale() : 0F;
    }


    /**
     * The blur slot of the deferred GUI: vanilla composites the layers up to the one
     * {@code GuiGraphicsExtractor.applyBlur()} marked, blurs the framebuffer here, then draws the rest.
     * BBS marks that layer under its overlays and dashboard tint ({@link InterfaceBlur#apply}),
     * so its own box blur with the live radius runs in the slot; frames without a BBS mark
     * (vanilla screens, pause menu) keep vanilla's blur.
     */
    @Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true)
    private void bbs$fractionalScissor(ScreenRectangle rect, RenderPass pass, CallbackInfo info)
    {
        float scale = bbs$scale();

        if (scale <= 0F)
        {
            return;
        }

        Window window = Minecraft.getInstance().getWindow();
        int height = window.getHeight();
        int width = window.getWidth();

        /* Vanilla's own arithmetic with a float scale: bottom-left origin, and a rect that rounds down
         * to nothing still clamps to zero rather than going negative.
         *
         * Clamping is not cosmetic: renderpearl rejects a scissor that leaves the render area
         * ("Scissor at 90, -1 with size 2070x40 is out of bounds"), and an element flush with the
         * bottom edge rounds to y = -1 whenever the framebuffer height is odd (675 * 2 = 1350
         * against a 1351 px tall window). Same for the right/bottom edges. So intersect the scaled
         * rect with the framebuffer before handing it over. */
        int x = (int) (rect.position().x() * scale);
        int y = (int) (height - (rect.position().y() + rect.height()) * scale);
        int w = (int) (rect.width() * scale);
        int h = (int) (rect.height() * scale);

        x = Math.max(0, Math.min(x, width));
        y = Math.max(0, Math.min(y, height));
        w = Math.max(0, Math.min(w, width - x));
        h = Math.max(0, Math.min(h, height - y));

        pass.enableScissor(x, y, w, h);

        info.cancel();
    }
}
