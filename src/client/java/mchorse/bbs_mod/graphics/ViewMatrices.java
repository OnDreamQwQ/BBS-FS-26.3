package mchorse.bbs_mod.graphics;

import org.joml.Matrix4f;

/** 26.3 shim: mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix() no longer exists publicly. */
public class ViewMatrices
{
    public static final Matrix4f MODELVIEW = new Matrix4f();
    public static final Matrix4f PROJECTION = new Matrix4f();

    public static Matrix4f getModelViewMatrix()
    {
        return MODELVIEW;
    }

    public static Matrix4f getProjectionMatrix()
    {
        return PROJECTION;
    }
}
