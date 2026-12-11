package mchorse.bbs_mod.mixin.client;

import com.mojang.renderpearl.frontend.FrontendRenderPass;
import mchorse.bbs_mod.graphics.NativeDrawPassScope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unregisters an engine pass when the engine closes it, so a stale borrow cannot outlive it. */
@Mixin(FrontendRenderPass.class)
public class FrontendRenderPassMixin
{
    @Inject(method = "close", at = @At("HEAD"))
    public void bbs$vergesseFremdpass(CallbackInfo info)
    {
        NativeDrawPassScope.vergessen((FrontendRenderPass) (Object) this);
    }
}
