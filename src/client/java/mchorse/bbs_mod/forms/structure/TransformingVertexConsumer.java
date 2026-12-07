package mchorse.bbs_mod.forms.structure;
import com.mojang.blaze3d.vertex.PoseStack;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Applies a fixed position/normal transform (plus a per-block offset) to incoming vertices.
 * Needed for vanilla fluid rendering: {@code BlockRenderDispatcher.renderFluid} ignores the
 * {@code PoseStack} and emits chunk-local coordinates ({@code pos & 15}), so this wrapper
 * re-adds the chunk base offset and applies the current pose matrix manually.
 */
public class TransformingVertexConsumer implements VertexConsumer
{
    private final Matrix4f positionMatrix;
    private final Matrix3f normalMatrix;
    private final Vector4f position = new Vector4f();
    private final Vector3f normal = new Vector3f();

    private VertexConsumer delegate;
    private float offsetX;
    private float offsetY;
    private float offsetZ;

    public TransformingVertexConsumer(Matrix4f positionMatrix, Matrix3f normalMatrix)
    {
        this.positionMatrix = positionMatrix;
        this.normalMatrix = normalMatrix;
    }

    public TransformingVertexConsumer target(VertexConsumer delegate, float offsetX, float offsetY, float offsetZ)
    {
        this.delegate = delegate;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;

        return this;
    }

    
    public VertexConsumer vertex(float x, float y, float z)
    {
        this.position.set(x + this.offsetX, y + this.offsetY, z + this.offsetZ, 1F);
        this.positionMatrix.transform(this.position);
        this.delegate.addVertex(this.position.x, this.position.y, this.position.z);

        return this;
    }

    
    public VertexConsumer color(int red, int green, int blue, int alpha)
    {
        this.delegate.setColor(red, green, blue, alpha);

        return this;
    }

    
    public VertexConsumer texture(float u, float v)
    {
        this.delegate.setUv(u, v);

        return this;
    }

    
    public VertexConsumer overlay(int u, int v)
    {
        /* TODO(26.3): this.delegate.setOverlay(u, v); */

        return this;
    }

    
    public VertexConsumer light(int u, int v)
    {
        this.delegate.setLight(((u & 0xFFFF) << 16) | (v & 0xFFFF));

        return this;
    }

    
    /* 26.3: VertexConsumer declares setNormal(float,float,float) (was normal). */
    public VertexConsumer setNormal(float x, float y, float z)
    {
        this.normal.set(x, y, z);
        this.normalMatrix.transform(this.normal);
        /* TODO(26.3): this.delegate.normal(this.normal.x, this.normal.y, this.normal.z); */

        return this;
    }

    /* Both abstract in 1.21.11 where 1.21.1 had defaults; neither is transformed here. */

    
    public VertexConsumer color(int argb)
    {
        this.delegate.setColor(argb);

        return this;
    }

    
    /* 26.3: VertexConsumer declares setLineWidth(float) (was lineWidth). */
    public VertexConsumer setLineWidth(float width)
    {
        this.delegate.setLineWidth(width);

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
