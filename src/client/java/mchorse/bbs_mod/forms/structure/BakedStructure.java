package mchorse.bbs_mod.forms.structure;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Pose;
/**
 * 26.3 port: the block-model baking pipeline was replaced wholesale (BlockRenderDispatcher /
 * BlockModelPart / Sheets / TexturedRenderLayers are gone; 26.3 goes through
 * BlockModelRenderState + LevelExtractor). Re-implementing the tesselator on top of that is a
 * large piece of work, so for now this keeps the public contract and bakes nothing: structure
 * previews render empty instead of crashing.
 */
public class BakedStructure
{
    private static int globalGeneration;

    private final StructureRenderWorld world;
    private final int generation;

    private BakedStructure(StructureRenderWorld world)
    {
        this.world = world;
        this.generation = globalGeneration;
    }

    public static void invalidateAll()
    {
        globalGeneration += 1;
    }

    public boolean isValidFor(StructureRenderWorld world)
    {
        return this.world == world && this.generation == globalGeneration;
    }

    public static BakedStructure bake(StructureRenderData data, StructureRenderWorld world)
    {
        return new BakedStructure(world);
    }

    public void render(PoseStack.Pose entry, CustomVertexConsumerProvider consumers, int contextLight, int tint)
    {
        return;
        // TODO(26.3): 26.3 渲染改为 BlockModelRenderState/LevelExtractor，暂不烘焙
    }
}
