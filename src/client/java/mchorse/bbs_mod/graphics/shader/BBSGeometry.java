package mchorse.bbs_mod.graphics.shader;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;

import mchorse.bbs_mod.graphics.BBSBounds;

/**
 * CPU copy of a mesh that can be uploaded as transient or cached GPU buffers. BBS2 keeps
 * the raw vertex/index bytes so the same geometry can be re-uploaded for a different
 * vertex format conversion.
 */
public final class BBSGeometry implements AutoCloseable
{
    private static final Set<CachedBuffers> LIVE = Collections.newSetFromMap(new IdentityHashMap<>());

    private final byte[] vertices;
    private final byte[] indices;
    private final MeshData.DrawState state;
    private final boolean cached;
    private CachedBuffers buffers;
    private Map<VertexFormat, BBSGeometry> conversions;
    private boolean closed;
    private Vector3fc[] bounds;

    public static BBSGeometry create(PrimitiveTopology topology, VertexFormat format, Consumer<BufferBuilder> writer)
    {
        try (ByteBufferBuilder memory = new ByteBufferBuilder(1536))
        {
            BufferBuilder builder = new BufferBuilder(memory, topology, format);

            writer.accept(builder);

            MeshData mesh = builder.buildOrThrow();

            try
            {
                return new BBSGeometry(mesh, true);
            }
            finally
            {
                mesh.close();
            }
        }
    }

    public static BBSGeometry copyOf(MeshData mesh)
    {
        return new BBSGeometry(mesh, true);
    }

    public static BBSGeometry triangles(ByteBuffer vertices, VertexFormat format, boolean cached)
    {
        if (format.getStepRate() != 0 || format.getVertexSize() <= 0 || vertices.remaining() % (format.getVertexSize() * 3) != 0)
        {
            throw new IllegalArgumentException("Triangle vertices do not match the vertex format");
        }

        int count = vertices.remaining() / format.getVertexSize();

        return new BBSGeometry(copy(vertices), null, new MeshData.DrawState(format, count, count, PrimitiveTopology.TRIANGLES, IndexType.INT), cached);
    }

    public static void closeAll()
    {
        for (CachedBuffers buffers : List.copyOf(LIVE))
        {
            buffers.close();
        }
    }

    private static byte[] copy(ByteBuffer buffer)
    {
        byte[] bytes = new byte[buffer.remaining()];

        buffer.duplicate().get(bytes);

        return bytes;
    }

    private static byte[] indices(MeshData mesh)
    {
        ByteBuffer data = mesh.indexBuffer();

        if (data != null)
        {
            return copy(data);
        }

        MeshData.DrawState state = mesh.drawState();

        if (state.primitiveTopology() != PrimitiveTopology.QUADS && state.primitiveTopology() != PrimitiveTopology.LINES)
        {
            return null;
        }

        ByteBuffer indices = ByteBuffer.allocate(state.indexCount() * state.indexType().bytes).order(ByteOrder.nativeOrder());
        int[] order = state.primitiveTopology() == PrimitiveTopology.LINES
            ? new int[] {0, 1, 2, 3, 2, 1}
            : new int[] {0, 1, 2, 2, 3, 0};
        int vertex = 0;

        while (vertex + 3 < state.vertexCount())
        {
            for (int index : order)
            {
                if (state.indexType() == IndexType.SHORT)
                {
                    indices.putShort((short) (vertex + index));
                }
                else
                {
                    indices.putInt(vertex + index);
                }
            }

            vertex += 4;
        }

        return indices.array();
    }

    private static ByteBuffer copy(TransientMemory memory, byte[] bytes)
    {
        ByteBuffer data = memory.allocateCpu(bytes.length, 4L);

        data.put(bytes).flip();

        return data;
    }

    public BBSGeometry(MeshData mesh, boolean cached)
    {
        this(copy(mesh.vertexBuffer()), indices(mesh), mesh.drawState(), cached);
    }

    private BBSGeometry(byte[] vertices, byte[] indices, MeshData.DrawState state, boolean cached)
    {
        this.vertices = vertices;
        this.indices = indices;
        this.state = state;
        this.cached = cached;
    }

    public MeshData.DrawState getState()
    {
        return this.state;
    }

    boolean isCached()
    {
        return this.cached;
    }

    ByteBuffer vertices()
    {
        return ByteBuffer.wrap(this.vertices).asReadOnlyBuffer().order(ByteOrder.nativeOrder());
    }

    ByteBuffer indices()
    {
        return this.indices == null ? null : ByteBuffer.wrap(this.indices).asReadOnlyBuffer().order(ByteOrder.nativeOrder());
    }

    BBSGeometry convert(VertexFormat format, Supplier<ByteBuffer> converter)
    {
        BBSGeometry geometry;

        if (this.conversions != null && (geometry = this.conversions.get(format)) != null)
        {
            return geometry;
        }

        ByteBuffer vertices = converter.get();

        if (vertices.remaining() != Math.multiplyExact(this.state.vertexCount(), format.getVertexSize()))
        {
            throw new IllegalArgumentException("Converted vertices do not match the vertex format");
        }

        MeshData.DrawState state = new MeshData.DrawState(format, this.state.vertexCount(), this.state.indexCount(), this.state.primitiveTopology(), this.state.indexType());
        BBSGeometry converted = new BBSGeometry(copy(vertices), this.indices, state, this.cached && !this.closed);

        if (this.cached && !this.closed)
        {
            if (this.conversions == null)
            {
                this.conversions = new IdentityHashMap<>();
            }

            this.conversions.put(format, converted);
        }

        return converted;
    }

    public void visitBounds(Matrix4fc transform, Consumer<Vector3fc> output)
    {
        if (this.bounds == null)
        {
            BBSBounds bounds = new BBSBounds();
            VertexFormatElement position = this.state.format().getElement("Position");

            if (position != null && position.format() == GpuFormat.RGB32_FLOAT)
            {
                ByteBuffer vertices = ByteBuffer.wrap(this.vertices).order(ByteOrder.nativeOrder());
                Vector3f point = new Vector3f();

                for (int i = 0; i < this.state.vertexCount(); i++)
                {
                    int offset = i * this.state.format().getVertexSize() + position.offset();

                    bounds.accept(point.set(vertices.getFloat(offset), vertices.getFloat(offset + 4), vertices.getFloat(offset + 8)));
                }
            }

            this.bounds = bounds.corners();
        }

        Vector3f point = new Vector3f();

        for (Vector3fc corner : this.bounds)
        {
            output.accept(point.set(corner).mulPosition(transform));
        }
    }

    boolean hasIndices()
    {
        return this.indices != null;
    }

    Buffers prepare(CommandEncoder encoder)
    {
        if (this.state.indexCount() == 0)
        {
            return new Buffers(null, null);
        }

        TransientMemory memory = encoder.transientMemory();

        if (!this.cached || this.closed)
        {
            GpuBufferSlice vertices = memory.uploadGpu(copy(memory, this.vertices), 4L, 32);
            GpuBufferSlice indices = this.indices == null ? null : memory.uploadGpu(copy(memory, this.indices), 4L, 64);

            return new Buffers(vertices, indices);
        }

        if (this.buffers == null || this.buffers.closed)
        {
            GpuDevice device = RenderSystem.getDevice();
            GpuBuffer vertices = device.createBuffer(() -> "BBS cached vertices", 32, copy(memory, this.vertices));
            GpuBuffer indices = null;

            try
            {
                if (this.indices != null)
                {
                    indices = device.createBuffer(() -> "BBS cached indices", 64, copy(memory, this.indices));
                }

                this.buffers = new CachedBuffers(vertices, indices);

                LIVE.add(this.buffers);
            }
            catch (Error | RuntimeException e)
            {
                vertices.close();

                if (indices != null)
                {
                    indices.close();
                }

                throw e;
            }
        }

        return new Buffers(this.buffers.vertices.slice(), this.buffers.indices == null ? null : this.buffers.indices.slice());
    }

    @Override
    public void close()
    {
        if (this.closed)
        {
            return;
        }

        this.closed = true;

        if (this.conversions != null)
        {
            for (BBSGeometry geometry : this.conversions.values())
            {
                geometry.close();
            }

            this.conversions.clear();
        }

        if (this.buffers != null && !this.buffers.closed)
        {
            CachedBuffers retired = this.buffers;

            this.buffers = null;

            RenderSystem.queueFencedTask(retired::close);
        }
    }

    private static final class CachedBuffers implements AutoCloseable
    {
        private final GpuBuffer vertices;
        private final GpuBuffer indices;
        private boolean closed;

        private CachedBuffers(GpuBuffer vertices, GpuBuffer indices)
        {
            this.vertices = vertices;
            this.indices = indices;
        }

        @Override
        public void close()
        {
            if (this.closed)
            {
                return;
            }

            this.closed = true;

            LIVE.remove(this);

            try
            {
                this.vertices.close();
            }
            finally
            {
                if (this.indices != null)
                {
                    this.indices.close();
                }
            }
        }
    }

    record Buffers(GpuBufferSlice vertices, GpuBufferSlice indices)
    {}
}
