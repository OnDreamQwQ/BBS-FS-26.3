package mchorse.bbs_mod.mixin.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.SortedSet;

@Mixin(LevelRenderer.class)
public interface WorldRendererAccessor
{
    @Accessor("blockBreakingProgressions")
    public Long2ObjectMap<SortedSet<BlockDestructionProgress>> bbs$getBlockBreakingProgressions();

    /** {@code LevelRenderer.renderBuffers} is private; the 26.3 FeatureRenderDispatcher needs it. */
    @Accessor("renderBuffers")
    public RenderBuffers bbs$getRenderBuffers();
}
