package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.utils.keys.SdlInput;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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

    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$keyPress(long window, int action, KeyEvent event, CallbackInfo info)
    {
        if (bbs$keyLogged < 40)
        {
            bbs$keyLogged += 1;
            System.out.println("[BBS-KEY] keyPress key=" + event.key() + " action=" + action + " screen=" + bbs$tag());
        }

        /* 26.3 never delivered charTyped/textInput to a BBS screen in any observed session, so typing has to be
         * derived from the raw key press (SDL scancode + shift state). Only when a text box actually consumed the
         * character do we cancel, otherwise letters would stop reaching the editor's shortcuts. */
        if (action == 0)
        {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.gui == null)
        {
            return;
        }

        Screen screen = minecraft.gui.screen();

        if (!(screen instanceof UIScreen bbsScreen))
        {
            return;
        }

        int codepoint = SdlInput.charFromScancode((int) event.key(), (int) event.modifiers());

        if (codepoint == 0)
        {
            return;
        }

        if (bbsScreen.bbs$feedTyped(codepoint))
        {
            info.cancel();
        }
    }

    /**
     * Feed the code point straight into the BBS menu and cancel the vanilla dispatch.
     *
     * <p>26.3's own {@code charTyped} bails out before it ever calls {@code Screen.charTyped} when
     * {@code gui.overlay() != null} (disassembled), so a screen that keeps an overlay alive gets no typing at all -
     * exactly the "text boxes are dead" symptom, with no exception anywhere. Handling the event here, ahead of every
     * gate, makes typing independent of that condition; cancelling keeps the menu from receiving it twice.</p>
     */
    @Inject(method = "charTyped(JLnet/minecraft/client/input/CharacterEvent;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$charTyped(long window, CharacterEvent event, CallbackInfo info)
    {
        if (bbs$charLogged < 40)
        {
            bbs$charLogged += 1;
            System.out.println("[BBS-KEY] charTyped cp=" + event.codepoint() + " screen=" + bbs$tag());
        }

        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.gui == null)
        {
            return;
        }

        Screen screen = minecraft.gui.screen();

        if (screen instanceof UIScreen bbsScreen)
        {
            UIScreen.bbs$charPathAlive = true;

            if (bbsScreen.bbs$textInput(new String(Character.toChars(event.codepoint()))) > 0)
            {
                info.cancel();
            }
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
            int consumed = bbsScreen.bbs$textInput(text);

            System.out.println("[BBS-KEY] textInput fed=" + consumed
                + (consumed == 0 ? " (no text box consumed it: nothing has focus)" : ""));
        }
    }
}
