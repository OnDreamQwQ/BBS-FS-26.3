package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Video export draws at a resolution the window does not have, so while a recording is
 * running every size read has to answer with the video's size: the render target, the GUI
 * layout and the mouse mapping all take their numbers from here.
 *
 * <p>26.3 reshuffled this interface, and the reshuffle is a contract change, not a rename:
 * <ul>
 *   <li>{@code setScaleFactor(int)} became {@code setGuiScale(int)};</li>
 *   <li>{@code scaleFactor/scaledWidth/scaledHeight} became
 *       {@code guiScale/guiScaledWidth/guiScaledHeight};</li>
 *   <li>{@code getScaledWidth()/getScaledHeight()} became
 *       {@code getGuiScaledWidth()/getGuiScaledHeight()};</li>
 *   <li>the two {@code getFramebufferWidth()/getFramebufferHeight()} getters are gone. The
 *       size is now read once as an immutable {@link Window.FramebufferSize} record from
 *       {@code queryFramebufferSize()}, so the override moves to that single call site --
 *       hooking the old pair would have been dead code that still compiled.</li>
 * </ul>
 */
@Mixin(Window.class)
public class WindowMixin
{
    @Shadow private int width;
    @Shadow private int height;
    @Shadow private int framebufferWidth;
    @Shadow private int framebufferHeight;
    @Shadow private int guiScaledWidth;
    @Shadow private int guiScaledHeight;
    @Shadow private int guiScale;

    /**
     * While BBS UI is open, its ui_scale setting replaces whatever scale vanilla derived from the
     * guiScale option.
     *
     * <p>On 1.21.1 {@code Window.scaleFactor} was a double and one override was the whole story. In
     * 26.3 it is an {@code int}, so the fractional scale cannot ride this argument: the window is
     * given the nearest whole step (only ever read as a resolution hint, the GUI item atlas
     * re-renders when it changes) and the fractional value is applied to the two things that decide
     * how big a GUI pixel actually is, the gui-scaled size below and, in {@code GuiRendererMixin},
     * the GUI projection and scissor. Anything else that maps GUI units to pixels must go through
     * {@link BBSModClient#getGUIScale()} rather than read the window's rounded factor.</p>
     */
    @ModifyVariable(method = "setGuiScale", at = @At("HEAD"), argsOnly = true)
    private int bbs$overrideGuiScale(int guiScale)
    {
        float custom = BBSModClient.getCustomGUIScale();

        if (custom > 0F)
        {
            return Math.max(1, Math.round(BBSModClient.clampGUIScale(custom, this.framebufferWidth, this.framebufferHeight)));
        }

        return guiScale;
    }

    /**
     * The size of the GUI in its own units, recomputed against the FRACTIONAL scale.
     *
     * <p>Vanilla has just divided the framebuffer by the rounded factor. These two fields are what
     * every screen lays itself out in and what the mouse position is converted through, so writing
     * them here is what actually makes ui_scale 1.5 mean 1.5 -- rounded up, exactly as vanilla
     * rounds its own division, so the last partial GUI pixel still exists.</p>
     */
    @Inject(method = "setGuiScale", at = @At("TAIL"))
    private void bbs$fractionalScaledSize(int guiScale, CallbackInfo info)
    {
        float custom = BBSModClient.getCustomGUIScale();

        if (custom <= 0F)
        {
            return;
        }

        float scale = BBSModClient.clampGUIScale(custom, this.framebufferWidth, this.framebufferHeight);

        this.guiScaledWidth = (int) Math.ceil(this.framebufferWidth / scale);
        this.guiScaledHeight = (int) Math.ceil(this.framebufferHeight / scale);
    }

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    public void onGetWidth(CallbackInfoReturnable<Integer> info)
    {
        if (BBSRendering.canReplaceFramebuffer())
        {
            info.setReturnValue(BBSRendering.getVideoWidth());
        }
    }

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    public void onGetHeight(CallbackInfoReturnable<Integer> info)
    {
        if (BBSRendering.canReplaceFramebuffer())
        {
            info.setReturnValue(BBSRendering.getVideoHeight());
        }
    }

    /**
     * The one place the framebuffer size is read in 26.3. Everything that used to call
     * {@code getFramebufferWidth()/getFramebufferHeight()} goes through this record, so
     * answering here answers all of them.
     */
    @Inject(method = "queryFramebufferSize", at = @At("HEAD"), cancellable = true)
    public void onQueryFramebufferSize(CallbackInfoReturnable<Window.FramebufferSize> info)
    {
        if (BBSRendering.canReplaceFramebuffer())
        {
            double scale = BBSModClient.getOriginalFramebufferScale();

            info.setReturnValue(new Window.FramebufferSize(
                (int) (BBSRendering.getVideoWidth() * scale),
                (int) (BBSRendering.getVideoHeight() * scale)
            ));
        }
    }

    @Inject(method = "getGuiScaledWidth", at = @At("HEAD"), cancellable = true)
    public void onGetGuiScaledWidth(CallbackInfoReturnable<Integer> info)
    {
        if (BBSRendering.canReplaceFramebuffer())
        {
            /* The same fractional scale the GUI projection uses (see bbs$fractionalScaledSize) --
             * the window's rounded factor here would lay the interface out at one scale while it
             * is drawn at another for every exported frame. */
            info.setReturnValue((int) (BBSRendering.getVideoWidth() / (double) BBSModClient.getGUIScale() * BBSModClient.getOriginalFramebufferScale()));
        }
    }

    @Inject(method = "getGuiScaledHeight", at = @At("HEAD"), cancellable = true)
    public void onGetGuiScaledHeight(CallbackInfoReturnable<Integer> info)
    {
        if (BBSRendering.canReplaceFramebuffer())
        {
            info.setReturnValue((int) (BBSRendering.getVideoHeight() / (double) BBSModClient.getGUIScale() * BBSModClient.getOriginalFramebufferScale()));
        }
    }
}
