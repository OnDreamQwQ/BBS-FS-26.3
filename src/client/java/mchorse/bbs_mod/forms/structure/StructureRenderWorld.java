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
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.ColorResolver;
import org.jetbrains.annotations.Nullable;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biomes;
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

    public StructureRenderWorld(StructureRenderData data, String biomeId)
    {
        this.data = data;
        this.biome = resolveBiome(biomeId);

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
        Biome biome = identifier == null ? null : registry.getValue(identifier);

        if (biome == null)
        {
            biome = registry.getValue(Biomes.PLAINS);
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

    
    public LevelLightEngine getLightEngine()
    {
        /* The structure never consults the vanilla light engine: getLightLevel is overridden and
         * StructureLighting supplies the values. EMPTY keeps the interface contract without
         * building a light engine over a virtual world. */
        return LevelLightEngine.EMPTY;
    }

    @Override
    public CardinalLighting cardinalLighting()
    {
        return CardinalLighting.DEFAULT;
    }

    
    public int getBlockTint(BlockPos pos, ColorResolver colorResolver)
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

    @Override
    public int getMinY()
    {
        return 0;
    }
}
