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

    /** 提交一个已经 {@code build()} 出来的网格。调用后仍由调用方负责 {@code built.close()}。 */
    public static void submit(SubmitNodeCollector collector, PoseStack stack, RenderType layer, MeshData built)
    {
        if (collector == null || layer == null || built == null || stack == null)
        {
            return;
        }

        /* Everything the GUI draws goes through here, so this is the one place that can keep a pipeline the
         * engine cannot execute out of the preview's pass. Inside a preview the collector is the engine's own
         * SubmitNodeStorage, and FeatureRenderDispatcher executes it: a BBS pipeline there dies on a null
         * uniform buffer, past every catch we own (crash 2026-12-10 21:03:56). Dropping the draw keeps the
         * frame alive; the model and grid are on engine layers now, so what is lost is the tail of the
         * preview's chrome until the BBS2 render stack replaces this path. */
        if (mchorse.bbs_mod.graphics.ModelPreviewRenderer.ACTIVE
            && !mchorse.bbs_mod.graphics.ModelPreviewRenderer.isEngineLayer(layer))
        {
            mchorse.bbs_mod.graphics.ModelPreviewRenderer.skipLayer(
                layer.pipeline() == null ? String.valueOf(layer) : String.valueOf(layer.pipeline().getLocation()));

            return;
        }

        MeshData.DrawState state = built.drawState();
        VertexFormat format = state.format();
        byte[] vertices = copy(built.vertexBuffer());
        byte[] indices = copy(built.indexBuffer());
        int vertexCount = state.vertexCount();
        int indexCount = state.indexCount();
        boolean intIndices = String.valueOf(state.indexType()).contains("INT") && !String.valueOf(state.indexType()).contains("SHORT") && !String.valueOf(state.indexType()).contains("BYTE");

        countLayer(layer);
        collector.submitCustomGeometry(stack, layer, (pose, consumer) ->
            replay(vertices, indices, vertexCount, indexCount, intIndices, format, pose, consumer));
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
        VertexFormat format, PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer consumer)
    {
        int stride = format.getVertexSize();
        List<Slot> slots = new ArrayList<>();

        for (VertexFormatElement element : format.getElements())
        {
            slots.add(new Slot(element));
        }

        ByteBuffer vertexBuffer = ByteBuffer.wrap(vertices).order(ByteOrder.LITTLE_ENDIAN);

        int drawCount = indexCount > 0 ? indexCount : vertexCount;

        for (int i = 0; i < drawCount; i++)
        {
            int vertexIndex = i;

            if (indexCount > 0 && indices != null)
            {
                ByteBuffer indexBuffer = ByteBuffer.wrap(indices).order(ByteOrder.LITTLE_ENDIAN);
                int byteOffset = i * (intIndices ? 4 : 2);

                if (byteOffset + (intIndices ? 4 : 2) <= indices.length)
                {
                    vertexIndex = intIndices ? indexBuffer.getInt(byteOffset) : (indexBuffer.getShort(byteOffset) & 0xFFFF);
                }
            }

            int base = vertexIndex * stride;

            if (base < 0 || base + stride > vertices.length)
            {
                break;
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
                    case "Normal" -> normal = slot.read(vertexBuffer, base);
                    default -> {}
                }
            }

            if (position == null || position.length < 3)
            {
                continue;
            }

            com.mojang.blaze3d.vertex.VertexConsumer out = consumer.addVertex(pose, position[0], position[1], position[2]);

            /* The destination layer owns the vertex format, not the captured mesh. Writing only the
             * elements the source happened to carry leaves the rest unset, and 26.3 treats "unset" as a
             * hard error: BufferBuilder.endLastVertex() throws "Missing elements in vertex: UV2, UV3,
             * Normal, LineWidth" and takes the WHOLE frame down (it escapes the preview's own flush and
             * kills the game while a form is drawn). So every element is written unconditionally, with
             * the value that means "no data": white, zero UVs, no overlay, full-bright lightmap, up
             * normal, unit line width. */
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
}