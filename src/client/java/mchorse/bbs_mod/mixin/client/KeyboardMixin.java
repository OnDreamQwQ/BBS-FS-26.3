package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.Minecraft;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 replaced {@code KeyboardHandler.onKey(long, int, int, int, int)} with
 * {@code keyPress(long, int, KeyEvent)}: the key code, scancode and modifier mask moved into
 * the {@link KeyEvent} record. The handler bodies already took that shape, so only the target
 * name and the end-key call had to move -- and the call had been left as a TODO, which meant
 * the whole key-triggered animation path (morph states, item states) was dead while still
 * compiling.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardMixin
{
    @Inject(method = "keyPress", at = @At("HEAD"))
    public void onOnKey(long window, int action, KeyEvent keyInput, CallbackInfo info)
    {
        BBSRendering.lastAction = action;
    }

    /**
     * Swallow the vanilla debug-overlay toggle while a BBS screen is open.
     *
     * <p>Vanilla toggles it straight from the key handler without checking whether a screen is
     * up, so pressing F3 inside the film or form editor opened Minecraft's debug HUD over the
     * editor. Redirecting just this call leaves every other key path -- including the routing
     * that delivers the key to the BBS screen itself -- untouched; cancelling outright would
     * have starved the editor of input. {@code require = 0}: if 26.3 reworks the debug overlay
     * again the redirect simply stops applying instead of failing the whole class.
     */
    @Redirect(
        method = "keyPress",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;toggleDebugOverlay()V"),
        require = 0
    )
    private void bbs$skipDebugToggleInEditor(DebugScreenEntryList profile)
    {
        if (UIScreen.getCurrentMenu() == null)
        {
            profile.toggleDebugOverlay();
        }
    }

    @Inject(method = "keyPress", at = @At("TAIL"))
    public void onOnEndKey(long window, int action, KeyEvent keyInput, CallbackInfo info)
    {
        BBSModClient.onEndKey(window, keyInput.key(), keyInput.keycode(), action, keyInput.modifiers(), info);
    }
}
