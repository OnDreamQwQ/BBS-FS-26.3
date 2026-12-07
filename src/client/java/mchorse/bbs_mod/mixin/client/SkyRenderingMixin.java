package mchorse.bbs_mod.mixin.client;
import net.minecraft.client.color.item.Constant;

import mchorse.bbs_mod.client.BBSRendering;
import com.mojang.blaze3d.vertex.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(SkyRendering.class)
public class SkyRenderingMixin
{
    @ModifyConstant(method = "renderCelestialBodies", constant = @Constant(floatValue = -90F))
    private float rotateSunHorizontally(float rotation)
    {
        return rotation + BBSRendering.getSunHorizontalRotation();
    }
}
