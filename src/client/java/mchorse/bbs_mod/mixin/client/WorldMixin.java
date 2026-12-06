package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public class WorldMixin
{
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    public void onGetRainGradient(CallbackInfo info)
    {
        Double rainFactor = BBSRendering.getWeather();

        if (rainFactor != null)
        {
            /* TODO(26.3): info.setReturnValue(rainFactor.floatValue()); */
        }
    }
}