package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.fog.FogModifier;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(FogRenderer.class)
public interface FogRendererAccessor
{
    @Accessor("FOG_MODIFIERS")
    static List<FogModifier> bbs$getFogModifiers()
    {
        throw new UnsupportedOperationException();
    }
}
