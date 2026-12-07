package mchorse.bbs_mod.forms.structure;
import net.minecraft.core.BlockPos;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeKeys;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.chunk.ChunkProvider;
import net.minecraft.world.level.chunk.light.LightSourceView;
import net.minecraft.world.level.chunk.light.LightingProvider;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.BlockGetter;
/**
 * Virtual world that feeds vanilla block/fluid renderers from a {@link StructureRenderData}:
 * neighbor lookups make smooth AO work, {@link #getColor} resolves grass/foliage/water tint
 * against a SELECTED biome (the form's "biome" property) instead of a real-world position.
 *
 * <p>Light comes from {@link StructureLighting}: constant full skylight, and block light traced
 * through the structure from its own emitters.</p>
 */
public class StructureRenderWorld implements BlockAndTintGetter
{
    private final StructureRenderData data;
    private final Biome biome;
    private final LightingProvider lighting;

    public StructureRenderWorld(StructureRenderData data, String biomeId)
    {
        this.data = data;
        this.biome = resolveBiome(biomeId);

        /* Never queried for actual light (getLightLevel is overridden), but BlockAndTintGetter
         * requires a non-null provider for default methods */
        this.lighting = new LightingProvider(new ChunkProvider()
        {
            @Nullable
            
            public LightSourceView getChunk(int chunkX, int chunkZ)
            {
                return null;
            }

            
            public net.minecraft.world.level.BlockGetter getWorld()
            {
                return StructureRenderWorld.this;
            }
        }, false, false);
    }

    private static Biome resolveBiome(String id)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null)
        {
            return null;
        }

        /* 1.21.11: DynamicRegistryManager.get() is gone; getOrThrow is the direct replacement here
         * (the biome registry is always present on a loaded client world). */
        Registry<Biome> registry = mc.level.registryAccess().lookupOrThrow(Registries.BIOME);
        Identifier identifier = Identifier.tryParse(id == null ? "" : id);
        Biome biome = identifier == null ? null : registry.get(identifier);

        if (biome == null)
        {
            /* TODO(26.3): biome = registry.get(BiomeKeys.PLAINS); */
        }

        if (biome == null)
        {
            for (Biome b : registry)
            {
                return b;
            }
        }

        return biome;
    }

    
    public float getBrightness(Direction direction, boolean shaded)
    {
        return StructureLighting.getBrightness(direction, shaded);
    }

    
    public LightingProvider getLightingProvider()
    {
        return this.lighting;
    }

    
    public int getColor(BlockPos pos, ColorResolver colorResolver)
    {
        if (this.biome == null)
        {
            return -1;
        }

        return colorResolver.getColor(this.biome, pos.getX(), pos.getZ());
    }

    
    public int getLightLevel(LightLayer type, BlockPos pos)
    {
        return this.data.getLighting().getLightLevel(type, pos);
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos)
    {
        return null;
    }

    @Override
    public BlockState getBlockState(BlockPos pos)
    {
        return this.data.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(BlockPos pos)
    {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public int getHeight()
    {
        return Math.max(this.data.size.getY(), 16);
    }

    
    public int getBottomY()
    {
        return 0;
    }
}
