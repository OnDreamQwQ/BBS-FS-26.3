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
import java.util.List;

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
    private MeshReplay()
    {}

    /** 提交一个已经 {@code build()} 出来的网格。调用后仍由调用方负责 {@code built.close()}。 */
    public static void submit(SubmitNodeCollector collector, PoseStack stack, RenderType layer, MeshData built)
    {
        if (collector == null || layer == null || built == null || stack == null)
        {
            return;
        }

        MeshData.DrawState state = built.drawState();
        VertexFormat format = state.format();
        byte[] vertices = copy(built.vertexBuffer());
        byte[] indices = copy(built.indexBuffer());
        int vertexCount = state.vertexCount();
        int indexCount = state.indexCount();
        boolean intIndices = String.valueOf(state.indexType()).contains("INT") && !String.valueOf(state.indexType()).contains("SHORT") && !String.valueOf(state.indexType()).contains("BYTE");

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
                    case "Color" -> color = slot.read(vertexBuffer, base);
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

            if (color != null)
            {
                out.setColor(color.length > 0 ? color[0] : 1F, color.length > 1 ? color[1] : 1F,
                    color.length > 2 ? color[2] : 1F, color.length > 3 ? color[3] : 1F);
            }

            if (uv0 != null && uv0.length >= 2)
            {
                out.setUv(uv0[0], uv0[1]);
            }

            if (uv1 != null && uv1.length >= 2)
            {
                out.setOverlay(pack(uv1[0], uv1[1]));
            }

            if (uv2 != null && uv2.length >= 2)
            {
                out.setLight(pack(uv2[0], uv2[1]));
            }

            if (normal != null && normal.length >= 3)
            {
                out.setNormal(pose, normal[0], normal[1], normal[2]);
            }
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
        return (Math.round(u * 65535F) & 0xFFFF) | ((Math.round(v * 65535F) & 0xFFFF) << 16);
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

    /** 一个顶点元素：名字 + 偏移 + 通道格式（从 GpuFormat 名字里解析通道数与位宽）。 */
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
            int underscore = format.indexOf('_');
            String layout = underscore >= 0 ? format.substring(0, underscore) : format;

            int digits = 0;

            while (digits < layout.length() && Character.isDigit(layout.charAt(layout.length() - 1 - digits)))
            {
                digits++;
            }

            int bits = digits > 0 ? Integer.parseInt(layout.substring(layout.length() - digits)) : 32;
            String prefix = layout.substring(0, layout.length() - digits);

            this.channels = prefix.length();
            this.bytesPerChannel = Math.max(1, bits / 8);
            this.floating = format.contains("FLOAT");
        }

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
                    FloatBuffer floats = buffer.asFloatBuffer();
                    out[i] = floats.get(at / 4);
                }
                else if (this.bytesPerChannel == 1)
                {
                    out[i] = (buffer.get(at) & 0xFF) / 255F;
                }
                else if (this.bytesPerChannel == 2)
                {
                    out[i] = (buffer.getShort(at) & 0xFFFF) / 65535F;
                }
                else
                {
                    out[i] = buffer.getFloat(at);
                }
            }

            return out;
        }
    }
}
