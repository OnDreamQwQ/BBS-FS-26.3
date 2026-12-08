package mchorse.bbs_mod.forms.structure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;

/**
 * 26.3 port of the block-model baking used by structure previews.
 *
 * <p>2.7 drove {@code BlockRenderManager.renderBatched} into a {@code BufferBuilder} and then
 * re-packed the vertex bytes. In 26.3 that path is gone: block geometry comes out of
 * {@link ModelBlockRenderer#tesselateBlock} as <b>quads</b> handed to a {@link BlockQuadOutput},
 * and the vertex format lives in {@code com.mojang.renderpearl} (indexed buffers, no plain
 * stride-32 buffer to copy). So instead of copying raw bytes we keep the decoded vertices and
 * re-emit them through a normal {@link VertexConsumer} — same visual result, less bit-twiddling.</p>
 *
 * <p>Quads are grouped by {@link BakedQuad.MaterialInfo#layer()}, which is where 26.3 keeps the
 * block→{@link ChunkSectionLayer} decision that 2.7 read off {@code RenderType}. Solid and cutout
 * share {@code entityCutout}, translucent gets {@code entityTranslucentCull} so glass and water stay
 * see-through instead of turning into opaque slabs.</p>
 *
 * <p><b>Known gap</b>: fluids are not baked yet (2.7 used Fabric's {@code FluidRenderHandlerRegistry};
 * 26.3 has {@code FluidStateModelSet}).</p>
 *
 * <p>Coordinates are baked exactly as {@code tesselateBlock} produces them (world-relative to the
 * given {@link BlockPos}), and {@link #render} applies the caller's pose unchanged — this matches
 * how 2.7 replayed its baked buffer.</p>
 */
public class BakedStructure
{
    private static int globalGeneration;

    /** Layer order is fixed so the translucent pass always goes last. */
    private static final ChunkSectionLayer[] LAYERS = {
        ChunkSectionLayer.SOLID,
        ChunkSectionLayer.CUTOUT,
        ChunkSectionLayer.TRANSLUCENT
    };

    private final StructureRenderWorld world;
    private final int generation;
    private final Map<ChunkSectionLayer, List<Vertex>> byLayer = new EnumMap<>(ChunkSectionLayer.class);

    private BakedStructure(StructureRenderWorld world)
    {
        this.world = world;
        this.generation = globalGeneration;

        for (ChunkSectionLayer layer : LAYERS)
        {
            this.byLayer.put(layer, new ArrayList<>());
        }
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
        BakedStructure result = new BakedStructure(world);
        Map<BlockPos, BlockState> blocks = data.getBlocks();

        if (blocks.isEmpty())
        {
            return result;
        }

        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();
        ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, minecraft.getBlockColors());

        QuadSink sink = new QuadSink(result.byLayer);

        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet())
        {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();

            if (state.isAir())
            {
                continue;
            }

            BlockStateModel model = models.get(state);

            if (model == null)
            {
                continue;
            }

            /* seed 只影响草/花这类随机偏移的模型；用方块坐标当种子，结果稳定可复现。
             * 注意：tesselateBlock 会把传进去的 x/y/z 原样交给 BlockQuadOutput.put()（字节码里是
             * fload_2/fload_3/fload_4），所以这里必须传方块的世界坐标，由 sink 加到 quad 顶点上；
             * 传 0 的话所有方块都会被叠到原点。 */
            renderer.tesselateBlock(sink, pos.getX(), pos.getY(), pos.getZ(), world, pos, state, model, pos.asLong());
        }

        return result;
    }

    public void render(PoseStack.Pose entry, CustomVertexConsumerProvider consumers, int contextLight, int tint)
    {
        int contextBlock = contextLight & 0xFFFF;
        int contextSky = (contextLight >> 16) & 0xFFFF;
        int tintA = (tint >>> 24) & 0xFF;
        int tintR = (tint >> 16) & 0xFF;
        int tintG = (tint >> 8) & 0xFF;
        int tintB = tint & 0xFF;

        for (ChunkSectionLayer layer : LAYERS)
        {
            List<Vertex> vertices = this.byLayer.get(layer);

            if (vertices.isEmpty())
            {
                continue;
            }

            RenderType renderType = layer == ChunkSectionLayer.TRANSLUCENT
                ? RenderTypes.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS)
                : RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
            VertexConsumer out = consumers.getBuffer(renderType);

            for (Vertex v : vertices)
            {
                int color = v.color();
                int r = ((color >> 16) & 0xFF) * tintR / 255;
                int g = ((color >> 8) & 0xFF) * tintG / 255;
                int b = (color & 0xFF) * tintB / 255;
                int a = ((color >>> 24) & 0xFF) * tintA / 255;

                int light = v.light();
                int block = Math.max(light & 0xFFFF, contextBlock);
                int sky = Math.max((light >> 16) & 0xFFFF, contextSky);

                out.addVertex(entry, v.x(), v.y(), v.z())
                    .setColor(r, g, b, a)
                    .setUv(v.u(), v.v())
                    .setOverlay(v.overlay())
                    .setLight((block & 0xFFFF) | ((sky & 0xFFFF) << 16))
                    .setNormal(entry, v.nx(), v.ny(), v.nz());
            }
        }
    }

    private record Vertex(float x, float y, float z, float u, float v, int color, int light, int overlay,
                          float nx, float ny, float nz)
    {
    }

    /** Decodes the quads 26.3 hands us into plain vertices we can replay later. */
    private record QuadSink(Map<ChunkSectionLayer, List<Vertex>> byLayer) implements BlockQuadOutput
    {
        @Override
        public void put(float x, float y, float z, BakedQuad quad, QuadInstance instance)
        {
            ChunkSectionLayer layer = quad.materialInfo().layer();
            List<Vertex> out = this.byLayer.get(layer == null ? ChunkSectionLayer.SOLID : layer);

            /* 26.3 的 UV 是 float 位模式打包在 long 里（UVPair.pack/unpackU/unpackV）。 */
            Direction direction = quad.direction();
            float nx = direction == Direction.EAST ? 1F : (direction == Direction.WEST ? -1F : 0F);
            float ny = direction == Direction.UP ? 1F : (direction == Direction.DOWN ? -1F : 0F);
            float nz = direction == Direction.SOUTH ? 1F : (direction == Direction.NORTH ? -1F : 0F);
            int overlay = instance.overlayCoords();

            for (int i = 0; i < 4; i++)
            {
                Vector3fc pos = quad.position(i);
                long packed = quad.packedUV(i);
                float u = UVPair.unpackU(packed);
                float v = UVPair.unpackV(packed);

                out.add(new Vertex(
                    pos.x() + x, pos.y() + y, pos.z() + z, u, v,
                    instance.getColor(i), instance.getLightCoords(i), overlay,
                    nx, ny, nz
                ));
            }
        }
    }
}
