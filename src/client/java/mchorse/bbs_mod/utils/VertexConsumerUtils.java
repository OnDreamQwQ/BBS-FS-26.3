package mchorse.bbs_mod.utils;

import org.joml.Matrix3x2fc;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** 26.3 port: the 2D-matrix addVertex overload was removed from VertexConsumer. */
public final class VertexConsumerUtils
{
    private VertexConsumerUtils()
    {}

    public static VertexConsumer addVertex(VertexConsumer vc, Matrix3x2fc matrix, float x, float y)
    {
        float tx = matrix.m00() * x + matrix.m10() * y + matrix.m20();
        float ty = matrix.m01() * x + matrix.m11() * y + matrix.m21();

        return vc.addVertex(tx, ty, 0.0F);
    }
}
