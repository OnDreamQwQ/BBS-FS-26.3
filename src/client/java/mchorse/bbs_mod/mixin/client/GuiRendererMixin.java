package mchorse.bbs_mod.mixin.client;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.render.special.BbsFormGuiElementRenderer;
import mchorse.bbs_mod.graphics.gui.BBSGuiRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.vorschau.VorschauGitterRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.vorschau.VorschauModellRenderer;
import mchorse.bbs_mod.ui.utils.InterfaceBlur;
import net.minecraft.client.Minecraft;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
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
        /* A copy, because vanilla builds the registry from an immutable List.of(...) and would throw on
         * add(). This is the only place a BBS renderer can enter that registry: the engine looks states up
         * by their class (GuiRenderer.preparePictureInPictureState) and silently skips any state whose class
         * no renderer claims — which is why the preview rendered nothing at all while this method was a
         * pass-through, with no error anywhere. */
        List<PictureInPictureRenderer<?>> renderers = new ArrayList<>(original);

        /* BBS-replayed GUI geometry (BBSGuiRenderState): the panel records its own meshes in the UI
         * phase and this renderer draws them in a pass of its own. A state whose class no renderer
         * claims is dropped silently by the engine, so leaving this out blanks every preview. */
        renderers.add(new BBSGuiRenderer());

        /* Preview models (VorschauModellZustand): the panel queues the model as a picture-in-picture
         * from UIFormRenderer#renderUserModel, and this renderer is what actually draws it. */
        renderers.add(new VorschauModellRenderer());

        /* Ground grid of the previews (VorschauGitterZustand), queued by UIModelRenderer#renderGrid. */
        renderers.add(new VorschauGitterRenderer());

        /* Form-list thumbnails (MiniaturZustand / MiniaturSammelZustand), queued by
         * FormRenderer#renderLive through Miniaturschlange and submitted at the end of the UI pass. */
        renderers.add(new mchorse.bbs_mod.ui.framework.elements.utils.vorschau.MiniaturRenderer());
        renderers.add(new mchorse.bbs_mod.ui.framework.elements.utils.vorschau.MiniaturSammelRenderer());

        bbs$reportRegistry(renderers);

        return renderers;
    }

    private static boolean bbs$registryReported;

    /**
     * One line listing what actually entered the picture-in-picture registry. {@code GuiRenderer} builds its
     * lookup map from {@link PictureInPictureRenderer#getRenderStateClass()} and resolves a state with
     * {@code map.get(state.getClass())}, silently skipping anything no renderer claims — so "the preview is
     * blank" and "our renderer never entered" look identical from outside. Verified against 26.3's bytecode:
     * the constructor takes {@code List<PictureInPictureRenderer<?>>} as its third argument and collects the
     * {@code getRenderStateClass()} keys, which is exactly what this hook rewrites.
     */
    private static void bbs$reportRegistry(List<PictureInPictureRenderer<?>> renderers)
    {
        if (bbs$registryReported)
        {
            return;
        }

        bbs$registryReported = true;

        StringBuilder names = new StringBuilder();

        for (PictureInPictureRenderer<?> renderer : renderers)
        {
            if (names.length() > 0)
            {
                names.append(',');
            }

            names.append(renderer.getClass().getSimpleName()).append('(').append(renderer.getRenderStateClass().getSimpleName()).append(')');
        }

        String text = names.toString();

        org.slf4j.LoggerFactory.getLogger("BBS/preview").info("[BBS-PREVIEW] gui renderers={} [{}]",
            renderers.size(), text.length() > 240 ? text.substring(0, 240) + "…" : text);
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
     * The same fractional scale, applied to the GUI projection.
     *
     * <p>26.3 builds the GUI ortho from {@code WindowRenderState.width / guiScale}, and guiScale is an
     * {@code int}: with ui_scale 1.5 the interface is laid out in 1440 units ({@code WindowMixin} writes
     * guiScaledWidth) but projected as if the screen were 1080 units wide. Everything is then drawn 1.33x
     * too large, the right and bottom quarters fall off screen, and the scissor -- already scaled by
     * {@link #bbs$scale()} -- disagrees with it. Rescaling the two extents here is the whole fix: geometry,
     * text and blits all travel through this one projection.</p>
     *
     * <p>Both upstream references solve this differently, and neither covers our case directly. BBS2 shrinks
     * its own draw matrix by {@code effektiv/guiScale} and converts the mouse back ({@code UISkala.rest} /
     * {@code UISkala.nachBbs}); CML 3.0 swaps in its own projection around its own draw pass
     * ({@code BbsGuiScale.withBbsWindowScale}). We submit deferred GUI state to vanilla, so the pass is not
     * ours to wrap -- but the projection is still ours to correct, and correcting it keeps the mouse
     * coordinates (already fractional through {@code WindowMixin}) in the same units as the layout.</p>
     */
    @Redirect(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/Projection;setupOrtho(FFFFZ)V"))
    private void bbs$fractionalGuiProjection(Projection projection, float near, float far,
                                             float guiWidth, float guiHeight, boolean flag)
    {
        float scale = bbs$scale();
        int vanillaScale = Minecraft.getInstance().getWindow().getGuiScale();

        if (scale > 0F && vanillaScale > 0 && scale != (float) vanillaScale)
        {
            /* guiWidth/guiHeight arrived divided by vanillaScale; the layout wants `scale` instead. */
            float ratio = vanillaScale / scale;

            guiWidth *= ratio;
            guiHeight *= ratio;
        }

        projection.setupOrtho(near, far, guiWidth, guiHeight, flag);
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
