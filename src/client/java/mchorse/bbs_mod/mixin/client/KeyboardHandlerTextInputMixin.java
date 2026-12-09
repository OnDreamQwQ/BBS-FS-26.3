package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 delivers typed text through {@code KeyboardHandler.textInput(long, String)} (the composed/IME path)
 * in addition to {@code charTyped}. Our diagnostics showed {@code Screen.charTyped} never firing for the BBS
 * screens, so every text box in the editor was dead. This feeds the same characters through the existing
 * menu path, but only while {@link UIScreen#bbs$charPathAlive} is false - a platform that does reach charTyped
 * must not receive the character twice.
 */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerTextInputMixin
{
    @Inject(method = "textInput(JLjava/lang/String;)V", at = @At("HEAD"))
    private void bbs$textInput(long window, String text, CallbackInfo info)
    {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null || minecraft.gui == null || text == null || text.isEmpty())
        {
            return;
        }

        Screen screen = minecraft.gui.screen();

        if (screen instanceof UIScreen bbsScreen && !UIScreen.bbs$charPathAlive)
        {
            bbsScreen.bbs$textInput(text);
        }
    }
}
