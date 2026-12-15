package mchorse.bbs_mod.client.renderer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * 26.3 stand-in for vanilla's removed MultiBufferSource.BufferSource.
 *
 * Keeps one BufferBuilder per RenderType (sized by the caller's fixed buffer when it has one,
 * otherwise the shared fallback) and throws the built geometry away on endBatch: BBS draws its
 * forms through RenderType directly, so nothing here uploads a mesh. It exists so the form
 * renderers keep the 1.21.1 contract of getBuffer(RenderType) + endBatch().
 */
public class ImmediateBufferSource implements MultiBufferSource.BufferSource
{
    private final SequencedMap<RenderType, ByteBufferBuilder> layers;
    private final SequencedMap<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
    private final ByteBufferBuilder fallback;

    public ImmediateBufferSource(SequencedMap<RenderType, ByteBufferBuilder> layers, ByteBufferBuilder fallback)
    {
        this.layers = layers;
        this.fallback = fallback;
    }

    @Override
    public VertexConsumer getBuffer(RenderType renderType)
    {
        BufferBuilder builder = this.builders.get(renderType);

        if (builder == null)
        {
            ByteBufferBuilder allocator = this.layers.get(renderType);

            builder = new BufferBuilder(allocator == null ? this.fallback : allocator, renderType.primitiveTopology(), renderType.format());
            this.builders.put(renderType, builder);
        }

        return builder;
    }

    @Override
    public void endBatch()
    {
        for (RenderType renderType : new ArrayList<>(this.builders.keySet()))
        {
            this.endBatch(renderType);
        }
    }

    @Override
    public void endBatch(RenderType renderType)
    {
        BufferBuilder builder = this.builders.remove(renderType);

        if (builder != null)
        {
            MeshData data = builder.buildOrThrow();

            data.close();
        }
    }

    @Override
    public void endLastBatch()
    {
        RenderType last = null;

        for (RenderType renderType : this.builders.keySet())
        {
            last = renderType;
        }

        if (last != null)
        {
            this.endBatch(last);
        }
    }
}
