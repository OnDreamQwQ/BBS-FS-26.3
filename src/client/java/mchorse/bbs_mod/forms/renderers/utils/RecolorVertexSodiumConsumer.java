package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.renderpearl.api.vertex.VertexFormatElement;

import mchorse.bbs_mod.utils.colors.Color;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * The Sodium-aware recolor wrapper: Sodium's intrinsic vertex writers bypass the vanilla
 * {@link VertexConsumer} chain entirely (they push whole vertex blocks through
 * {@link VertexBufferWriter}), so a plain wrapper silently drops every intrinsic write.
 *
 * <p>Forwarding alone is not enough — the tint has to be applied to the block on the way through,
 * because the per-vertex {@code color} calls it would otherwise ride on are exactly what the
 * intrinsic path skips. On 1.21.1 that was done from the far end, by mixing into Sodium's
 * {@code ColorAttribute#set}; the block is patched here instead, which needs no mixin and so does
 * not care which Sodium version is installed (only the public writer API and the vertex format's
 * own element offsets are used).</p>
 */
public class RecolorVertexSodiumConsumer extends RecolorVertexConsumer implements VertexBufferWriter
{
    public RecolorVertexSodiumConsumer(VertexConsumer consumer, Color color)
    {
        super(consumer, color);
    }

    /**
     * Sodium's intrinsic entry point. Its name grew the {@code sodium$} prefix in this release, but the
     * contract is unchanged: the whole vertex block arrives as raw memory and vanilla
     * {@link VertexConsumer} calls never happen, so the tint has to be painted into the block.
     */
    @Override
    public void sodium$push(MemoryStack memoryStack, long pointer, int count, VertexFormat vertexFormat)
    {
        if (!(this.consumer instanceof VertexBufferWriter writer))
        {
            return;
        }

        /* A form with no colour set is the common case and multiplies by one: hand the caller's own
         * block straight on rather than copying every vertex to change nothing. */
        if (isNeutral(this.color))
        {
            writer.sodium$push(memoryStack, pointer, count, vertexFormat);

            return;
        }

        /* The layout is self describing, so the colour slot comes from the format itself instead of a
         * hard-coded stride offset. A format without a colour element cannot be tinted at all. */
        VertexFormatElement colorElement = vertexFormat.getElement("Color");

        if (colorElement == null)
        {
            writer.sodium$push(memoryStack, pointer, count, vertexFormat);

            return;
        }

        int stride = vertexFormat.getVertexSize();
        int colorOffset = colorElement.offset();

        /* The pushed block belongs to the caller and may be handed on to other writers, so the
         * tint goes onto a copy taken on a frame of the caller's own stack. */
        try (MemoryStack stack = memoryStack.push())
        {
            long copy = stack.nmalloc(Integer.BYTES, count * stride);

            MemoryUtil.memCopy(pointer, copy, (long) count * stride);

            for (int i = 0; i < count; i++)
            {
                long at = copy + (long) i * stride + colorOffset;

                MemoryUtil.memPutInt(at, tintPackedABGR(MemoryUtil.memGetInt(at), this.color));
            }

            writer.sodium$push(stack, copy, count, vertexFormat);
        }
    }

    private static boolean isNeutral(Color color)
    {
        return color == null || (color.r == 1F && color.g == 1F && color.b == 1F && color.a == 1F);
    }
}
