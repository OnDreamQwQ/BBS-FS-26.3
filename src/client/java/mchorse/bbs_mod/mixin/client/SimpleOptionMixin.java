package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionInstance.class)
public class SimpleOptionMixin
{
    @Inject(method = "getValue", at = @At("HEAD"), cancellable = true)
    public void onGetValue(CallbackInfo info)
    {
        OptionInstance option = (OptionInstance) (Object) this;

        if (Minecraft.getInstance().options != null && option == Minecraft.getInstance().options.getGamma())
        {
            Double value = BBSRendering.getBrightness();

            if (value != null)
            {
                /* TODO(26.3): info.setReturnValue(value); */
            }
        }
    }
}