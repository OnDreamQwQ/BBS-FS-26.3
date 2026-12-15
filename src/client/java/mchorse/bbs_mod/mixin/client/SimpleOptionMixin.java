package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.3 renamed {@code OptionInstance.getValue} to {@code get()}. The target now returns
 * {@code T} (erased to {@code Object}), so the callback is a
 * {@link CallbackInfoReturnable} and has to set the value explicitly -- an unhooked
 * {@code get()} would return 0.0 through the cast and crush the brightness slider.
 */
@Mixin(OptionInstance.class)
public class SimpleOptionMixin
{
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    public void onGet(CallbackInfoReturnable<Object> info)
    {
        OptionInstance<?> option = (OptionInstance<?>) (Object) this;

        if (Minecraft.getInstance().options != null && option == Minecraft.getInstance().options.gamma())
        {
            Double value = BBSRendering.getBrightness();

            if (value != null)
            {
                info.setReturnValue(value);
            }
        }
    }
}
