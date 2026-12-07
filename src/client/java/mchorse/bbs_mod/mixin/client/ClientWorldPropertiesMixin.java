package mchorse.bbs_mod.mixin.client;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.BlockStateProperties.class)
public class ClientWorldPropertiesMixin
{
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    public void onGetTimeOfDay(CallbackInfo info)
    {
        Long timeOfDay = BBSRendering.getTimeOfDay();

        if (timeOfDay != null)
        {
            /* TODO(26.3): info.setReturnValue(timeOfDay); */
        }
    }
}