package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 26.3 replaced {@code getRainGradient(float)} (THUNDER) with {@code getRainLevel(float)}
 * (RAIN) -- the same 0..1 weather intensity the shader code multiplies the sky by, one
 * component over. The old name is gone, so the injection would not apply at all and the
 * overridden weather value would silently never reach the sky.
 */
@Mixin(Level.class)
public class WorldMixin
{
    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    public void onGetRainLevel(float partialTick, CallbackInfoReturnable<Float> info)
    {
        Double rainFactor = BBSRendering.getWeather();

        if (rainFactor != null)
        {
            info.setReturnValue(rainFactor.floatValue());
        }
    }
}
