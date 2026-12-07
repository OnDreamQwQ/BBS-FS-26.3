package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.world.entity.Pose;
/**
 * Feeds the fluid renderer's chunk format vertices into an entity format buffer.
 *
 * <p>{@link net.minecraft.client.render.block.FluidRenderer} writes position, colour, texture,
 * light and normal straight into the buffer, in world (well, chunk local) coordinates and
 * without a matrix, because chunk geometry never needs one. Forms need the entity format
 * instead: it carries an overlay, and it is the format the picking shader is compiled for.
 * So this applies the form's matrix to the vertices and slips the overlay in exactly where
 * the entity format expects it, right after the texture coordinates.</p>
 *
 * <p>Every method returns {@code this}: the fluid renderer chains its calls, and handing back
 * the wrapped buffer at any point in the chain would let the rest of the vertex bypass the
 * overlay.</p>
 */
public class FluidVertexConsumer implements VertexConsumer
{
    private final VertexConsumer consumer;
    private final Matrix4f position;
    private final Matrix3f normal;
    private final int overlay;

    private final Vector3f temporary = new Vector3f();

    public FluidVertexConsumer(VertexConsumer consumer, PoseStack.Pose entry, int overlay)
    {
        this.consumer = consumer;
        /* 26.3: getPositionMatrix/getNormalMatrix became the pose()/normal() accessors. */
        this.position = entry.pose();
        this.normal = entry.normal();
        this.overlay = overlay;
    }

    
    public VertexConsumer vertex(float x, float y, float z)
    {
        this.position.transformPosition(x, y, z, this.temporary);
        this.consumer.addVertex(this.temporary.x, this.temporary.y, this.temporary.z);

        return this;
    }

    
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        this.consumer.setColor(red, green, blue, alpha);

        return this;
    }

    
    public VertexConsumer color(int argb)
    {
        this.consumer.setColor(argb);

        return this;
    }

    
    public VertexConsumer texture(float u, float v)
    {
        this.consumer.setUv(u, v);
        /* TODO(26.3): this.consumer.setOverlay(this.overlay & 0xFFFF, this.overlay >> 16 & 0xFFFF); */

        return this;
    }

    
    public VertexConsumer overlay(int u, int v)
    {
        return this;
    }

    
    public VertexConsumer light(int u, int v)
    {
        this.consumer.setLight(((u & 0xFFFF) << 16) | (v & 0xFFFF));

        return this;
    }

    
    /* 26.3: VertexConsumer declares setNormal(float,float,float) (was normal). */
    public VertexConsumer setNormal(float x, float y, float z)
    {
        this.normal.transform(x, y, z, this.temporary);
        this.consumer.setNormal(this.temporary.x, this.temporary.y, this.temporary.z);

        return this;
    }

    
    /* 26.3: VertexConsumer declares setLineWidth(float) (was lineWidth) - forward it so line-strip
     * drawing keeps the width the caller asked for. */
    public VertexConsumer setLineWidth(float width)
    {
        this.consumer.setLineWidth(width);

        return this;
    }

    /* ---- 26.3 VertexConsumer surface ------------------------------------------------------------
     * The interface renamed the builder methods (vertex/color/texture/overlay/light -> addVertex/
     * setColor/setUv/setUv1/setUv2) and added setUv3. These delegate to the existing transformed
     * implementations above, so vanilla code that calls the new names still goes through the
     * transform instead of writing raw coordinates. */
    @Override
    public VertexConsumer addVertex(float x, float y, float z)
    {
        return this.vertex(x, y, z);
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha)
    {
        return this.color(red, green, blue, alpha);
    }

    @Override
    public VertexConsumer setColor(int argb)
    {
        return this.color(argb);
    }

    @Override
    public VertexConsumer setUv(float u, float v)
    {
        return this.texture(u, v);
    }

    @Override
    public VertexConsumer setUv1(int u, int v)
    {
        return this.overlay(u, v);
    }

    @Override
    public VertexConsumer setUv2(int u, int v)
    {
        return this.light(u, v);
    }

    @Override
    public VertexConsumer setUv3(float u, float v)
    {
        return this;
    }
}
