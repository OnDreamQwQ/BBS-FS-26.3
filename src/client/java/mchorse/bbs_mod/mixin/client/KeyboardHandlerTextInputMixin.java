package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.3 delivers typing through several entry points, and our diagnostics need to know which of them actually runs
 * for a BBS screen: {@code keyPress} (raw keys), {@code charTyped} (one code point, gated on the window handle and
 * on {@code gui.overlay()}) and {@code textInput} (composed / IME text). The editor's text boxes were dead in every
 * test, so {@link #bbs$textInput} forwards composed text into the menu whenever the charTyped path has not been seen
 * in this run - and the three {@code [BBS-KEY]} lines say which of them fires, for the next round of diagnosis.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerTextInputMixin
{
    private static int bbs$keyLogged;
    private static int bbs$charLogged;
    private static int bbs$textLogged;

    private static String bbs$tag()
    {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.gui == null)
        {
            return "no-gui";
        }

        Screen screen = minecraft.gui.screen();

        return screen == null ? "null" : screen.getClass().getSimpleName();
    }

    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), require = 0)
    private void bbs$keyPress(long window, int action, KeyEvent event, CallbackInfo info)
    {
        if (bbs$keyLogged < 40)
        {
            bbs$keyLogged += 1;
            System.out.println("[BBS-KEY] keyPress key=" + event.key() + " action=" + action + " screen=" + bbs$tag());
        }
    }

    @Inject(method = "charTyped(JLnet/minecraft/client/input/CharacterEvent;)Z", at = @At("HEAD"), require = 0)
    private void bbs$charTyped(long window, CharacterEvent event, CallbackInfoReturnable<Boolean> info)
    {
        if (bbs$charLogged < 40)
        {
            bbs$charLogged += 1;
            System.out.println("[BBS-KEY] charTyped cp=" + event.codepoint() + " screen=" + bbs$tag());
        }
    }

    @Inject(method = "textInput(JLjava/lang/String;)V", at = @At("HEAD"))
    private void bbs$textInput(long window, String text, CallbackInfo info)
    {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.gui == null || text == null || text.isEmpty())
        {
            return;
        }

        if (bbs$textLogged < 40)
        {
            bbs$textLogged += 1;
            System.out.println("[BBS-KEY] textInput text=" + text + " screen=" + bbs$tag());
        }

        Screen screen = minecraft.gui.screen();

        if (screen instanceof UIScreen bbsScreen && !UIScreen.bbs$charPathAlive)
        {
            System.out.println("[BBS-KEY] textInput fed=" + bbsScreen.bbs$textInput(text));
        }
    }
}
