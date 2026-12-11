package mchorse.bbs_mod.graphics.shader;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;

import mchorse.bbs_mod.client.BBSShaders;

/**
 * Rewrites one self-held model geometry into {@link BBSShaders#MODEL_TEXTURE_FORMAT}.
 *
 * <p>The cubic/BOBJ builders emit the engine ENTITY layout (Position, Color, UV0, UV1, UV2, Normal),
 * while {@code bbs:core/texture.vsh} reads Position, Color and UV0 through Sampler0. Binding the two
 * together works only as long as every attribute the shader reads happens to sit at the location the
 * ENTITY binding puts it at, and the two extra attributes (light coords, normal) are dead weight in
 * the pipeline. This rewrite copies the three attributes the shader actually reads into a layout that
 * is built from the same attribute list the shader declares, so the binding and the shader locations
 * cannot drift apart.</p>
 *
 * <p>The index table is re-synthesised by {@link BBSGeometry#create} ({@code {0,1,2, 2,3,0}} per quad),
 * which is exactly the table the ENTITY form pipeline uses; vertex order is preserved, so the copied
 * vertices keep their corners.</p>
 */
public final class BBSModelGeometry
{
    private BBSModelGeometry()
    {}

    /**
     * @return the re-emitted geometry, or null when {@link #unsupportedReason()} reports a layout
     *         that cannot be re-emitted (the caller then keeps drawing the source geometry).
     */
    public static BBSGeometry toModelTexture(BBSGeometry source)
    {
        if (unsupportedReason(source) != null)
        {
            return null;
        }

        MeshData.DrawState state = source.getState();
        VertexFormat format = state.format();
        VertexFormatElement position = format.getElement("Position");
        VertexFormatElement color = format.getElement("Color");
        VertexFormatElement uv0 = format.getElement("UV0");
        int stride = format.getVertexSize();
        int count = state.vertexCount();
        int p = position.offset();
        int c = color.offset();
        int u = uv0.offset();
        ByteBuffer data = source.vertices().duplicate().order(ByteOrder.nativeOrder());

        return BBSGeometry.create(state.primitiveTopology(), BBSShaders.MODEL_TEXTURE_FORMAT, builder ->
        {
            for (int i = 0; i < count; i++)
            {
                int base = i * stride;

                builder.addVertex(data.getFloat(base + p), data.getFloat(base + p + 4), data.getFloat(base + p + 8))
                    .setColor(data.get(base + c) & 0xFF, data.get(base + c + 1) & 0xFF, data.get(base + c + 2) & 0xFF, data.get(base + c + 3) & 0xFF)
                    .setUv(data.getFloat(base + u), data.getFloat(base + u + 4));
            }
        });
    }

    /**
     * @return null when the source can be re-emitted, otherwise a short human-readable reason that
     *         ends up in the fallback log line.
     */
    public static String unsupportedReason(BBSGeometry source)
    {
        MeshData.DrawState state = source.getState();
        VertexFormat format = state.format();

        if (state.primitiveTopology() != PrimitiveTopology.QUADS)
        {
            return "topology " + state.primitiveTopology();
        }

        VertexFormatElement position = format.getElement("Position");
        VertexFormatElement color = format.getElement("Color");
        VertexFormatElement uv0 = format.getElement("UV0");

        if (position == null || color == null || uv0 == null)
        {
            return "layout " + describe(format);
        }

        if (position.format() != GpuFormat.RGB32_FLOAT)
        {
            return "position " + position.format();
        }

        if (color.format() != GpuFormat.RGBA8_UNORM)
        {
            return "color " + color.format();
        }

        if (uv0.format() != GpuFormat.RG32_FLOAT)
        {
            return "uv0 " + uv0.format();
        }

        return null;
    }

    /** {@code Position@0 Color@12 ...} — for the one-off layout diagnostics. */
    public static String describe(VertexFormat format)
    {
        StringBuilder builder = new StringBuilder();

        for (VertexFormatElement element : format.getElements())
        {
            if (builder.length() > 0)
            {
                builder.append(' ');
            }

            builder.append(element.name()).append('@').append(element.offset());
        }

        return builder.toString();
    }
}