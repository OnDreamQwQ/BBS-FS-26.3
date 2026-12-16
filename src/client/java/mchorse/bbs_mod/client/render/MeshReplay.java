package mchorse.bbs_mod.client.render;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 26.3 的提交桥：把 {@code RenderType#draw(MeshData)}（26.3 已删除）的旧调用，改写成
 * {@code SubmitNodeCollector#submitCustomGeometry(PoseStack, RenderType, CustomGeometryRenderer)}。
 *
 * <p>顶点布局是自描述的（{@code MeshData#drawState().format()} 给出元素名 + 字节偏移 + 通道格式），
 * 所以不需要在每个调用点重写"攒顶点"的代码：把 {@code vertexBuffer()} 拷出来，提交时按布局解码，
 * 再逐顶点写进 26.3 给的 {@link com.mojang.blaze3d.vertex.VertexConsumer}。</p>
 *
 * <p>为什么必须拷贝：{@code submitCustomGeometry} 的 lambda 是稍后执行的，而 {@code MeshData}
 * 背后的 {@code ByteBufferBuilder} 切片可能在 lambda 执行前就被 {@code close()} 回收。</p>
 */
public final class MeshReplay
{

    /**
     * {@code LightTexture.pack(15, 15)}: block light 15, sky light 15. Written when a replayed vertex
     * carries no UV2 of its own, so a form drawn into a lit layer is not pitch black.
     */
    private static final int PACKED_FULL_BRIGHT = 0x00F000F0;
    private MeshReplay()
    {}

    /** 提交一个已经 {@code build()} 出来的网格。顶点/索引在提交时已复制成 byte[]，这里会立刻 {@code built.close()}：网格来自共享的 {@code Tesselator} 缓冲，不关闭的话每次 build 都永久占住缓冲（2026-12-14 崩在 ByteBufferBuilder 2GB）。 */
    public static void submit(SubmitNodeCollector collector, PoseStack stack, RenderType layer, MeshData built)
    {
        if (collector == null || layer == null || built == null || stack == null)
        {
            return;
        }

        noteCaller(layer, built);

        /* Nothing to filter out any more: the old preview capture bracket that made a
         * BBS pipeline die inside the engine's own SubmitNodeStorage is gone with the off-screen base. The
         * picture-in-picture pass runs the pass's own sampler, so a layer submitted here is executed in a
         * frame that can carry it. */

        MeshData.DrawState state = built.drawState();
        VertexFormat format = state.format();
        byte[] vertices = copy(built.vertexBuffer());
        byte[] indices = copy(built.indexBuffer());
        int vertexCount = state.vertexCount();
        int indexCount = state.indexCount();
        boolean intIndices = String.valueOf(state.indexType()).contains("INT") && !String.valueOf(state.indexType()).contains("SHORT") && !String.valueOf(state.indexType()).contains("BYTE");

        logStructure(layer, built);
        countLayer(layer);
        com.mojang.renderpearl.api.pipeline.PrimitiveTopology topology = layer.primitiveTopology();
        com.mojang.renderpearl.api.pipeline.PrimitiveTopology sourceTopology = state.primitiveTopology();

        try
        {
            collector.submitCustomGeometry(stack, layer, (pose, consumer) ->
                replay(vertices, indices, vertexCount, indexCount, intIndices, format, topology, sourceTopology, pose, consumer));
        }
        finally
        {
            built.close();
        }
    }

    private static byte[] copy(ByteBuffer buffer)
    {
        if (buffer == null)
        {
            return null;
        }

        ByteBuffer source = buffer.duplicate();
        source.position(0);
        byte[] out = new byte[source.remaining()];
        source.get(out);

        return out;
    }

    private static void replay(byte[] vertices, byte[] indices, int vertexCount, int indexCount, boolean intIndices,
        VertexFormat format, com.mojang.renderpearl.api.pipeline.PrimitiveTopology topology,
        com.mojang.renderpearl.api.pipeline.PrimitiveTopology sourceTopology, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer consumer)
    {
        int stride = format.getVertexSize();
        List<Slot> slots = new ArrayList<>();

        for (VertexFormatElement element : format.getElements())
        {
            slots.add(new Slot(element));
        }

        ByteBuffer vertexBuffer = ByteBuffer.wrap(vertices).order(ByteOrder.LITTLE_ENDIAN);
        com.mojang.renderpearl.api.pipeline.PrimitiveTopology source = sourceTopology == null ? topology : sourceTopology;
        boolean indexed = indexCount > 0 && indices != null;
        ByteBuffer indexBuffer = indexed ? ByteBuffer.wrap(indices).order(ByteOrder.LITTLE_ENDIAN) : null;
        int indexWidth = intIndices ? 4 : 2;

        int drawCount = indexCount > 0 ? indexCount : vertexCount;

        /* A QUADS destination consumes four vertices per quad and ignores any index list. Feeding it the
         * six indices of two triangles makes every following quad start four vertices early, which shows up
         * as one clipped triangle and then a cascading mess. Collapse the [a,b,c,a,c,d] pattern back to
         * [a,b,c,d] so a triangle mesh can be replayed into a quad layer without deforming it. */
        boolean quadsPath = topology == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS
            && source == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS
            && indexed && indexCount % 6 == 0;

        logPath(quadsPath, indexCount, indices, intIndices, vertexCount, source, topology);

        if (quadsPath)
        {
            replayQuads(vertices, indices, vertexCount, indexCount, intIndices, format, slots, pose, consumer);

            return;
        }

        /* A TRIANGLES source is a triangle soup (indexed, or one vertex per index without an index list).
         * Feeding it to a QUADS consumer as-is makes the consumer group every four vertices and re-cut
         * the twelve vertices of a billboard into three quads, dropping one triangle ("one triangle
         * missing", 2026-12-15). Pad each triangle to a quad by repeating its last vertex (a,b,c,c). */
        if (topology == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS
            && source == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
        {
            int i = 0;

            for (; i + 2 < drawCount; i += 3)
            {
                int a = resolveIndex(indexBuffer, indexed, intIndices, indexWidth, i, vertexCount);
                int b = resolveIndex(indexBuffer, indexed, intIndices, indexWidth, i + 1, vertexCount);
                int c = resolveIndex(indexBuffer, indexed, intIndices, indexWidth, i + 2, vertexCount);

                emitVertex(vertexBuffer, a, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, b, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, c, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, c, stride, slots, pose, consumer);
            }

            for (; i < drawCount; i++)
            {
                emitVertex(vertexBuffer, resolveIndex(indexBuffer, indexed, intIndices, indexWidth, i, vertexCount), stride, slots, pose, consumer);
            }

            return;
        }

        /* Reverse mismatch: a QUADS mesh in a TRIANGLES destination must be expanded into two triangles
         * [a,b,c,a,c,d] per quad. An indexed quads buffer already lists that six-index sequence and is
         * replayed verbatim by the generic loop below; only non-indexed quad vertices (4 per quad) need
         * the expansion. */
        if (topology == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES
            && source == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS
            && !indexed)
        {
            int i = 0;

            for (; i + 3 < drawCount; i += 4)
            {
                emitVertex(vertexBuffer, i, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, i + 1, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, i + 2, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, i, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, i + 2, stride, slots, pose, consumer);
                emitVertex(vertexBuffer, i + 3, stride, slots, pose, consumer);
            }

            for (; i < drawCount; i++)
            {
                emitVertex(vertexBuffer, i, stride, slots, pose, consumer);
            }

            return;
        }

        for (int i = 0; i < drawCount; i++)
        {
            emitVertex(vertexBuffer, resolveIndex(indexBuffer, indexed, intIndices, indexWidth, i, vertexCount), stride, slots, pose, consumer);
        }
    }

    private static int resolveIndex(ByteBuffer indexBuffer, boolean indexed, boolean intIndices, int width, int i, int vertexCount)
    {
        if (!indexed)
        {
            return i;
        }

        return readIndex(indexBuffer, i, width, intIndices, vertexCount);
    }

    /**
     * Re-pack UV1/UV2 back to the raw 16-bit pair the consumer expects.
     *
     * <p>{@link Slot#read} normalises integer channels to 0..1, which is right for colour and wrong
     * for the overlay/light coordinates: those are 16-bit RENDER values, and truncating 0..1 to an
     * int yields 0 or 1 - i.e. every replayed mesh came out with light≈0 (dark) and overlay≈0.
     * Multiplying back by the same 65535 the reader divided by restores the original bits.</p>
     */
    public static int pack(float u, float v)
    {
        return ((int) u & 0xFFFF) | (((int) v & 0xFFFF) << 16);
    }

    /**
     * Read one named element of one vertex out of a captured buffer. Public so the picker replay can
     * decode the same self-describing layout instead of keeping its own copy of the element table.
     * Returns null when the format has no such element.
     */
    public static float[] element(VertexFormat format, ByteBuffer buffer, int base, String name)
    {
        for (VertexFormatElement element : format.getElements())
        {
            if (name.equals(element.name()))
            {
                return new Slot(element).read(buffer, base);
            }
        }

        return null;
    }

    /**
     * One vertex element: name, byte offset and the channel layout parsed out of the GpuFormat name.
     *
     * <p>The name shows up in two shapes and the old parser only survived one of them by accident:
     * Vulkan-style stacked components ({@code R8G8B8A8_UNORM}, {@code R32G32B32_SFLOAT}) and
     * shorthand ({@code FLOAT3}, {@code USHORT2}, {@code RGBA8}). Counting trailing digits as the bit
     * width - which is what the previous version did - turns {@code USHORT2} into "one byte per
     * channel", so every 16-bit overlay/light coordinate read as ~0. That is a silent dark mesh, not
     * a compile error, so the parser now recognises both shapes explicitly.</p>
     */
    /** Distinct submit call sites already reported, capped so a frame cannot flood the log. */
    private static final java.util.Set<String> CALLERS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * One line per distinct submit call site. The geometry dump below says <em>what</em> was submitted; this
     * says <em>who</em> submitted it, which is what a "[BBS geo]" line with no matching "[BBS mesh]" capture
     * line leaves open. Prints the two frames above every {@code MeshReplay} frame in the stack.
     */
    private static void noteCaller(RenderType layer, MeshData built)
    {
        if (CALLERS.size() >= 12)
        {
            return;
        }

        String first = "?";
        String second = "?";
        int found = 0;

        for (StackTraceElement element : new Throwable().getStackTrace())
        {
            String name = element.getClassName() + ":" + element.getLineNumber();

            if (name.startsWith("mchorse.bbs_mod.client.render.MeshReplay"))
            {
                continue;
            }

            if (found == 0)
            {
                first = name;
            }
            else
            {
                second = name;
                break;
            }

            found = 1;
        }

        String key = first + "<-" + second;

        if (!CALLERS.add(key))
        {
            return;
        }

        com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline =
            layer == null ? null : layer.pipeline();

        System.out.println("[BBS geo] caller=" + first + " <- " + second
            + " pipeline=" + (pipeline == null || pipeline.getLocation() == null ? "?" : pipeline.getLocation())
            + " verts=" + built.drawState().vertexCount()
            + " idx=" + built.drawState().indexCount()
            + " topology=" + built.drawState().primitiveTopology());
    }

    private static final class Slot
    {
        public final String name;
        private final int offset;
        private final int channels;
        private final int bytesPerChannel;
        private final boolean floating;

        public Slot(VertexFormatElement element)
        {
            this.name = element.name();
            this.offset = element.offset();

            String format = String.valueOf(element.format());
            String layout = format.contains("_") ? format.substring(0, format.indexOf('_')) : format;

            this.floating = format.contains("FLOAT");

            int stackedChannels = 0;
            int stackedBits = 0;

            java.util.regex.Matcher stacked = java.util.regex.Pattern.compile("([RGBAX])(\\d+)").matcher(layout);

            while (stacked.find())
            {
                stackedChannels++;
                stackedBits = Integer.parseInt(stacked.group(2));
            }

            int trailing = 0;
            int cut = layout.length();

            while (cut > 0 && Character.isDigit(layout.charAt(cut - 1)))
            {
                cut--;
            }

            if (cut < layout.length())
            {
                trailing = Integer.parseInt(layout.substring(cut));
            }

            String word = layout.substring(0, cut);

            if (cut == 0 && stackedChannels > 0)
            {
                /* Whole layout is stacked components: R8G8B8A8, R32G32B32_SFLOAT. */
                this.channels = stackedChannels;
                this.bytesPerChannel = Math.max(1, stackedBits / 8);
            }
            else if (word.chars().allMatch(c -> "RGBAX".indexOf(c) >= 0) && !word.isEmpty())
            {
                /* RGBA8, RGB32 - component letters then one shared bit width. */
                this.channels = word.length();
                this.bytesPerChannel = Math.max(1, (trailing > 0 ? trailing : 8) / 8);
            }
            else
            {
                /* FLOAT3, USHORT2, UBYTE4 - name then channel count. */
                this.channels = trailing > 0 ? trailing : 1;

                int bits = 32;

                if (word.endsWith("UBYTE") || word.endsWith("BYTE"))
                {
                    bits = 8;
                }
                else if (word.endsWith("USHORT") || word.endsWith("SHORT"))
                {
                    bits = 16;
                }

                this.bytesPerChannel = Math.max(1, bits / 8);
            }
        }

        /** Raw channel values: integers stay in their storage range (0..255, 0..65535). */
        public float[] read(ByteBuffer buffer, int base)
        {
            float[] out = new float[this.channels];
            int position = base + this.offset;

            for (int i = 0; i < this.channels; i++)
            {
                int at = position + i * this.bytesPerChannel;

                if (at + this.bytesPerChannel > buffer.capacity())
                {
                    break;
                }

                if (this.floating)
                {
                    if (at + 4 > buffer.capacity())
                    {
                        break;
                    }

                    out[i] = buffer.asFloatBuffer().get(at / 4);
                }
                else if (this.bytesPerChannel == 1)
                {
                    out[i] = buffer.get(at) & 0xFF;
                }
                else if (this.bytesPerChannel == 2)
                {
                    out[i] = buffer.getShort(at) & 0xFFFF;
                }
                else
                {
                    out[i] = buffer.getFloat(at);
                }
            }

            return out;
        }

        /** Raw values scaled to 0..1 - only meaningful for colour, where every channel is normalised. */
        public float[] readNormalized(ByteBuffer buffer, int base)
        {
            float[] out = this.read(buffer, base);
            float max = this.bytesPerChannel == 1 ? 255F : (this.bytesPerChannel == 2 ? 65535F : 1F);

            if (!this.floating && max > 1F)
            {
                for (int i = 0; i < out.length; i++)
                {
                    out[i] /= max;
                }
            }

            return out;
        }

        /** Normals are signed bytes/shorts (RGBA8_SNORM, BYTE, SHORT) in 26.3, not unsigned. */
        public float[] readNormal(ByteBuffer buffer, int base)
        {
            float[] out = this.read(buffer, base);

            if (this.floating)
            {
                return out;
            }

            float max = this.bytesPerChannel == 1 ? 127F : (this.bytesPerChannel == 2 ? 32767F : 1F);

            for (int i = 0; i < out.length; i++)
            {
                int raw = (int) out[i];

                if (this.bytesPerChannel == 1 && raw > 127)
                {
                    raw -= 256;
                }
                else if (this.bytesPerChannel == 2 && raw > 32767)
                {
                    raw -= 65536;
                }

                out[i] = Math.max(-1F, Math.min(1F, raw / max));
            }

            return out;
        }
    }
    /** Distinct-layer census: which pipeline actually receives model geometry ("drawn but black" starts here). */
    private static final Map<String, Integer> LAYERS = new HashMap<>();

    private static void countLayer(RenderType type)
    {
        String key;

        try
        {
            var pipeline = type.pipeline();

            key = pipeline == null ? String.valueOf(type) : String.valueOf(pipeline.getLocation());
        }
        catch (Throwable t)
        {
            key = String.valueOf(type);
        }

        if (LAYERS.size() >= 8 && !LAYERS.containsKey(key))
        {
            return;
        }

        int hits = LAYERS.merge(key, 1, Integer::sum);

        if (hits <= 2)
        {
            System.out.println("[BBS layer] " + key + (hits == 1 ? "  (first)" : "  (second)"));
        }
    }
    /* ---------------------------------------------------------------------------------------------- */

    /** Structural census of the first meshes: "clipped triangle" and "scrambled" both start as a number here. */
    private static int GEO_LOG = 2;
    private static int PATH_LOG = 4;
    private static int CORNER_LOG = 4;

    private static void logStructure(RenderType layer, MeshData built)
    {
        if (GEO_LOG <= 0)
        {
            return;
        }

        GEO_LOG--;

        MeshData.DrawState state = built.drawState();
        VertexFormat format = state.format();
        int stride = format.getVertexSize();
        StringBuilder elements = new StringBuilder();
        int elementBytes = 0;

        for (VertexFormatElement element : format.getElements())
        {
            Slot slot = new Slot(element);

            elements.append(element.name()).append("@").append(element.offset())
                .append("(").append(slot.channels * slot.bytesPerChannel).append(") ");
            elementBytes += slot.channels * slot.bytesPerChannel;
        }

        int vertexBytes = built.vertexBuffer() == null ? 0 : built.vertexBuffer().remaining();
        var topology = layer.primitiveTopology();
        int group = topology == com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS ? 6 : 3;

        System.out.println("[BBS geo] fmt=" + format + " elements=[" + elements.toString().trim() + "] stride=" + stride
            + " vertexCount=" + state.vertexCount() + " indexCount=" + state.indexCount() + " topology=" + topology
            + " indexType=" + state.indexType());

        if (stride != elementBytes)
        {
            System.out.println("[BBS geo] ERROR stride " + stride + " != sum(elements) " + elementBytes);
        }

        if (vertexBytes != state.vertexCount() * stride)
        {
            System.out.println("[BBS geo] ERROR vertexBuffer " + vertexBytes + " != vertexCount*stride " + (state.vertexCount() * stride));
        }

        if (state.indexCount() > 0 && state.indexCount() % group != 0)
        {
            System.out.println("[BBS geo] ERROR indexCount " + state.indexCount() + " is not a multiple of " + group + " for " + topology);
        }

        logFirstQuad(built, format);
    }

    /** Dump the first quad so a short index list or an out-of-range UV is visible without a debugger. */
    private static void logFirstQuad(MeshData built, VertexFormat format)
    {
        int stride = format.getVertexSize();
        ByteBuffer vertices = built.vertexBuffer() == null ? null : built.vertexBuffer().duplicate();

        if (vertices == null)
        {
            return;
        }

        vertices.order(ByteOrder.LITTLE_ENDIAN);
        vertices.position(0);

        List<Slot> slots = new ArrayList<>();

        for (VertexFormatElement element : format.getElements())
        {
            slots.add(new Slot(element));
        }

        for (int vertex = 0; vertex < 4 && (vertex + 1) * stride <= vertices.capacity(); vertex++)
        {
            int base = vertex * stride;
            float[] position = null;
            float[] uv = null;

            for (Slot slot : slots)
            {
                if ("Position".equals(slot.name))
                {
                    position = slot.read(vertices, base);
                }
                else if ("UV0".equals(slot.name))
                {
                    uv = slot.read(vertices, base);
                }
            }

            System.out.println("[BBS geo] v" + vertex
                + " pos=" + (position == null ? "-" : position[0] + "," + position[1] + "," + position[2])
                + " uv=" + (uv == null ? "-" : uv[0] + "," + uv[1]));
        }
    }

    /** Emit one destination vertex from a vertex index in the captured buffer. */
    private static void emitVertex(ByteBuffer vertexBuffer, int vertexIndex, int stride, List<Slot> slots,
        PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer consumer)
    {
        int base = vertexIndex * stride;

        if (base < 0 || base + stride > vertexBuffer.capacity())
        {
            return;
        }

        float[] position = null;
        float[] color = null;
        float[] uv0 = null;
        float[] uv1 = null;
        float[] uv2 = null;
        float[] normal = null;

        for (Slot slot : slots)
        {
            switch (slot.name)
            {
                case "Position" -> position = slot.read(vertexBuffer, base);
                case "Color" -> color = slot.readNormalized(vertexBuffer, base);
                case "UV0" -> uv0 = slot.read(vertexBuffer, base);
                case "UV1" -> uv1 = slot.read(vertexBuffer, base);
                case "UV2" -> uv2 = slot.read(vertexBuffer, base);
                case "Normal" -> normal = slot.readNormal(vertexBuffer, base);
                default -> {}
            }
        }

        if (position == null || position.length < 3)
        {
            return;
        }

        com.mojang.blaze3d.vertex.VertexConsumer out = consumer.addVertex(pose, position[0], position[1], position[2]);

        out.setColor(color == null ? 1F : (color.length > 0 ? color[0] : 1F),
            color == null ? 1F : (color.length > 1 ? color[1] : 1F),
            color == null ? 1F : (color.length > 2 ? color[2] : 1F),
            color == null ? 1F : (color.length > 3 ? color[3] : 1F));
        out.setUv(uv0 != null && uv0.length >= 2 ? uv0[0] : 0F, uv0 != null && uv0.length >= 2 ? uv0[1] : 0F);
        out.setOverlay(uv1 != null && uv1.length >= 2 ? pack(uv1[0], uv1[1]) : 0);
        out.setLight(uv2 != null && uv2.length >= 2 ? pack(uv2[0], uv2[1]) : PACKED_FULL_BRIGHT);
        out.setNormal(pose, normal != null && normal.length >= 3 ? normal[0] : 0F,
            normal != null && normal.length >= 3 ? normal[1] : 1F,
            normal != null && normal.length >= 3 ? normal[2] : 0F);
        out.setLineWidth(1.0F);
    }

    /** Replay an indexed triangle mesh into a QUADS destination by collapsing each pair of triangles back. */
    private static void replayQuads(byte[] vertices, byte[] indices, int vertexCount, int indexCount, boolean intIndices,
        VertexFormat format, List<Slot> slots, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer consumer)
    {
        int stride = format.getVertexSize();
        ByteBuffer vertexBuffer = ByteBuffer.wrap(vertices).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer indexBuffer = ByteBuffer.wrap(indices).order(ByteOrder.LITTLE_ENDIAN);
        int width = intIndices ? 4 : 2;

        for (int i = 0; i + 5 < indexCount; i += 6)
        {
            int a = readIndex(indexBuffer, i, width, intIndices, vertexCount);
            int b = readIndex(indexBuffer, i + 1, width, intIndices, vertexCount);
            int c = readIndex(indexBuffer, i + 2, width, intIndices, vertexCount);
            int f = readIndex(indexBuffer, i + 5, width, intIndices, vertexCount);

            if (CORNER_LOG > 0)
            {
                CORNER_LOG--;

                System.out.println("[BBS geo] quads i=" + i + " emitted corners a,b,c,f=[" + a + "," + b + "," + c + "," + f + "]");
            }

            emitVertex(vertexBuffer, a, stride, slots, pose, consumer);
            emitVertex(vertexBuffer, b, stride, slots, pose, consumer);
            emitVertex(vertexBuffer, c, stride, slots, pose, consumer);
            /* Positions 0, 1, 2 and 5 are the four distinct corners: [a,b,c, a,c,d] lists corner d
             * LAST, so taking position 3 would re-emit corner a and collapse the quad into a zero-area
             * triangle - which is exactly the "bottom edge has one triangle missing" report. */
            emitVertex(vertexBuffer, f, stride, slots, pose, consumer);
        }
    }

    /**
     * Proves which replay branch runs and what the index table actually holds. The old dump printed the
     * first four SOURCE vertices, which for a triangle-soup quad are {@code A,B,C,A} by construction and
     * therefore looks identical before and after any collapse fix. This line reports the branch decision
     * plus the first eight indices, so the emitted corner set can be checked without guessing.
     */
    private static void logPath(boolean quadsPath, int indexCount, byte[] indices, boolean intIndices, int vertexCount,
        com.mojang.renderpearl.api.pipeline.PrimitiveTopology sourceTopology, com.mojang.renderpearl.api.pipeline.PrimitiveTopology topology)
    {
        if (PATH_LOG <= 0)
        {
            return;
        }

        PATH_LOG--;

        StringBuilder values = new StringBuilder();
        int width = intIndices ? 4 : 2;
        int shown = Math.min(8, indexCount);

        if (indices != null && shown > 0)
        {
            ByteBuffer buffer = ByteBuffer.wrap(indices).order(ByteOrder.LITTLE_ENDIAN);

            for (int i = 0; i < shown; i++)
            {
                if (i > 0)
                {
                    values.append(',');
                }

                values.append(readIndex(buffer, i, width, intIndices, vertexCount));
            }
        }

        System.out.println("[BBS geo] path=" + (quadsPath ? "quads" : (indexCount > 0 ? "indexed" : "soup"))
            + " src=" + sourceTopology + " dst=" + topology
            + " indexCount=" + indexCount + " idx=[" + values + "]");
    }

    private static int readIndex(ByteBuffer buffer, int index, int width, boolean intIndices, int vertexCount)
    {
        int at = index * width;

        if (at + width > buffer.capacity())
        {
            return 0;
        }

        int value = intIndices ? buffer.getInt(at) : (buffer.getShort(at) & 0xFFFF);

        return value >= 0 && value < vertexCount ? value : 0;
    }
}
