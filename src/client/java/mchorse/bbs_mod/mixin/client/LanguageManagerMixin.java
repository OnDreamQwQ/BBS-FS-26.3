package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 made {@code LanguageManager} implement {@code ResourceManagerReloadListener}, so the
 * old {@code reload()} became {@code onResourceManagerReload(ResourceManager)}.
 *
 * <p>A mixin handler cannot carry {@code @Override} (the mixin class does not extend the target),
 * which is exactly why the lesson has to be enforced elsewhere: {@code tools/check-mixin-targets.py}
 * resolves every {@code method = "..."} against the jar, because a stale name here compiles fine,
 * is never injected, and silently stops BBS from re-reading its language file on F3+T -- with no
 * log line to show it.
 */
@Mixin(LanguageManager.class)
public class LanguageManagerMixin
{
    @Inject(method = "onResourceManagerReload", at = @At("TAIL"))
    public void onReload(ResourceManager resourceManager, CallbackInfo info)
    {
        BBSModClient.reloadLanguage(BBSModClient.getLanguageKey());
    }
}
