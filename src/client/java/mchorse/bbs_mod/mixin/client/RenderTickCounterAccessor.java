package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderTickCounter.Dynamic.class)
public interface RenderTickCounterAccessor
{
    @Accessor("tickProgress")
    public float bbs$getTickDelta();
}