package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.client.renderer.Tesselator;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;

public class Tesselator
{
    private static final ByteBufferBuilder BUFFER = new ByteBufferBuilder(2 * 1024 * 1024);
    private static final Tesselator INSTANCE = new Tesselator();

    public static Tesselator getInstance()
    {
        return INSTANCE;
    }

    public BufferBuilder begin(PrimitiveTopology topology, VertexFormat format)
    {
        /* One shared allocator for every batch in the mod. A ByteBufferBuilder only rewinds once
         * EVERY build() result has been closed; a single leaked MeshData keeps resultCount > 0, so
         * every later batch keeps appending until the 2 GB ceiling throws
         * (crash-2026-12-14_20.53.59: "Maximum capacity of ByteBufferBuilder exceeded").
         * discard() frees all completed-but-open results at the start of a new batch (it keeps an
         * un-built tail, so a nested batch survives) and is silent; the results' generation is
         * bumped, so a stale close() later is a no-op instead of a double free. */
        BUFFER.discard();

        return new BufferBuilder(BUFFER, topology, format);
    }
}
