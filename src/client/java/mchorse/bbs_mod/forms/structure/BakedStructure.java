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
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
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
 * <p>Fluids (2.7 used Fabric's {@code FluidRenderHandlerRegistry}) go through 26.3's
 * {@code FluidRenderer#tesselate}, which writes straight into a {@link VertexConsumer} instead of
 * handing out quads — so a small capture consumer decodes those streamed vertices into the same
 * {@link Vertex} records and the replay path stays identical.</p>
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

    /* One-off diagnostics for "the structure form draws nothing": bake inputs and outputs, each
     * distinct message at most once and never more than eight lines per session. */
    private static final org.apache.logging.log4j.Logger PROBE = org.apache.logging.log4j.LogManager.getLogger("bbs2-render-port");
    private static final java.util.Set<String> PROBED = new java.util.HashSet<>();

    private static void probeOnce(String key, java.util.function.Supplier<String> message)
    {
        if (PROBED.size() < 8 && PROBED.add(key))
        {
            PROBE.info("[BBS struct] " + message.get());
        }
    }

    private static int vertexCount(Map<ChunkSectionLayer, List<Vertex>> byLayer)
    {
        int total = 0;

        for (List<Vertex> vertices : byLayer.values())
        {
            if (vertices != null)
            {
                total += vertices.size();
            }
        }

        return total;
    }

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
            probeOnce("bake-empty", () -> "bake blocks=0 -> no geometry (the structure data has no blocks at all)");

            return result;
        }

        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();
        ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, minecraft.getBlockColors());
        FluidRenderer fluids = new FluidRenderer(minecraft.getModelManager().getFluidStateModelSet());

        QuadSink sink = new QuadSink(result.byLayer);
        FluidSink fluidSink = new FluidSink(result.byLayer);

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

            /* 流体（水源/岩浆/水logged）走另一条入口：FluidRenderer 直接把顶点写进 VertexConsumer，
             * 不经过 quad 回调，所以用 FluidSink 捕获后转成同一套 Vertex。 */
            FluidState fluid = state.getFluidState();

            if (!fluid.isEmpty())
            {
                fluids.tesselate(world, pos, fluidSink, state, fluid);
                fluidSink.flush();
            }
        }

        final int bakedBlocks = blocks.size();

        probeOnce("bake-done:" + result.byLayer.size(), () -> "bake blocks=" + bakedBlocks
            + " layers=" + result.byLayer.size() + " vertices=" + vertexCount(result.byLayer));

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

        SubmitNodeCollector sammler = consumers.sammler();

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

            if (sammler != null)
            {
                /* Collector mode (item/world/GUI submits): the submit-path provider's getBuffer()
                 * returns null by design, so the immediate loop below would throw an NPE for every
                 * block and fluid in the mesh. Hand the same decoded vertices to the collector as
                 * custom geometry instead; the engine executes the body when it prepares the frame. */
                PoseStack stapel = new PoseStack();
                stapel.last().set(entry);

                sammler.submitCustomGeometry(stapel, consumers.gemappt(renderType),
                    (pose, out) -> this.emit(out, pose, vertices, contextBlock, contextSky, tintR, tintG, tintB, tintA));

                continue;
            }

            VertexConsumer out = consumers.getBuffer(renderType);

            this.emit(out, entry, vertices, contextBlock, contextSky, tintR, tintG, tintB, tintA);
        }
    }

    private void emit(VertexConsumer out, PoseStack.Pose entry, List<Vertex> vertices,
                      int contextBlock, int contextSky, int tintR, int tintG, int tintB, int tintA)
    {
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

    /**
     * One block, and the fluid it holds, drawn straight into the given provider — the path a
     * block form needs. Same tesselate/capture pair as a structure, but the mesh is built and
     * thrown away per call instead of being cached, because a form holds a single state that the
     * user can change at any moment.
     *
     * <p>Tesselation happens at the origin, so the caller's {@code pose} is the only transform:
     * that keeps a block form's geometry in the same 0..1 space as its {@code BlockPos.ZERO}
     * counterpart and lets {@link #render} apply the pose unchanged.</p>
     */
    public static void renderBlock(CustomVertexConsumerProvider consumers, PoseStack.Pose pose,
                                   BlockAndTintGetter world, BlockPos pos, BlockState state, int light)
    {
        if (state.isAir())
        {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        BakedStructure mesh = new BakedStructure(null);
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);

        if (model != null)
        {
            ModelBlockRenderer renderer = new ModelBlockRenderer(true, true, minecraft.getBlockColors());

            renderer.tesselateBlock(new QuadSink(mesh.byLayer), 0F, 0F, 0F, world, pos, state, model, pos.asLong());
        }

        FluidState fluid = state.getFluidState();

        if (!fluid.isEmpty())
        {
            FluidSink sink = new FluidSink(mesh.byLayer);

            new FluidRenderer(minecraft.getModelManager().getFluidStateModelSet()).tesselate(world, pos, sink, state, fluid);
            sink.flush();
        }

        mesh.render(pose, consumers, light, -1);
    }

    /**
     * 26.3's fluid path: {@code FluidRenderer#tesselate} asks for a {@link VertexConsumer} per
     * {@link ChunkSectionLayer} and streams vertices into it. We capture them into the very same
     * {@link Vertex} shape the block path produces, so {@link #render} needs no special case.
     */
    private static final class FluidSink implements FluidRenderer.Output
    {
        private final Map<ChunkSectionLayer, List<Vertex>> byLayer;
        private final Map<ChunkSectionLayer, VertexCapture> captures = new EnumMap<>(ChunkSectionLayer.class);

        private FluidSink(Map<ChunkSectionLayer, List<Vertex>> byLayer)
        {
            this.byLayer = byLayer;
        }

        @Override
        public VertexConsumer getBuilder(ChunkSectionLayer layer)
        {
            ChunkSectionLayer key = layer == null ? ChunkSectionLayer.TRANSLUCENT : layer;
            List<Vertex> out = this.byLayer.get(key);

            if (out == null)
            {
                return new VertexCapture(new ArrayList<>());
            }

            return this.captures.computeIfAbsent(key, k -> new VertexCapture(out));
        }

        private void flush()
        {
            for (VertexCapture capture : this.captures.values())
            {
                capture.flush();
            }
        }
    }

    /** Minimal {@link VertexConsumer} that decodes a streamed vertex back into a {@link Vertex}. */
    private static final class VertexCapture implements VertexConsumer
    {
        private final List<Vertex> out;

        private boolean started;
        private float x, y, z;
        private float u, v;
        private float nx, ny = 1F, nz;
        private int color = 0xFFFFFFFF;
        private int light = 0xF000F0;
        private int overlay;

        private VertexCapture(List<Vertex> out)
        {
            this.out = out;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z)
        {
            this.flush();

            this.started = true;
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = 0F;
            this.v = 0F;
            this.nx = 0F;
            this.ny = 1F;
            this.nz = 0F;
            this.color = 0xFFFFFFFF;
            this.light = 0xF000F0;
            this.overlay = 0;

            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a)
        {
            this.color = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);

            return this;
        }

        @Override
        public VertexConsumer setColor(int argb)
        {
            this.color = argb;

            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v)
        {
            this.u = u;
            this.v = v;

            return this;
        }

        @Override
        public VertexConsumer setUv1(int u1, int v1)
        {
            this.overlay = (u1 & 0xFFFF) | ((v1 & 0xFFFF) << 16);

            return this;
        }

        @Override
        public VertexConsumer setUv2(int u2, int v2)
        {
            this.light = (u2 & 0xFFFF) | ((v2 & 0xFFFF) << 16);

            return this;
        }

        @Override
        public VertexConsumer setUv3(float u3, float v3)
        {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float nx, float ny, float nz)
        {
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;

            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width)
        {
            return this;
        }

        private void flush()
        {
            if (!this.started)
            {
                return;
            }

            this.started = false;
            this.out.add(new Vertex(this.x, this.y, this.z, this.u, this.v, this.color, this.light, this.overlay,
                this.nx, this.ny, this.nz));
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
