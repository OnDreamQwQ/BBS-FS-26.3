package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.DeltaTracker;

import com.mojang.blaze3d.vertex.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DeltaTracker.Dynamic.class)
public interface DeltaTrackerAccessor
{
    @Accessor("tickProgress")
    public float bbs$getTickDelta();
}