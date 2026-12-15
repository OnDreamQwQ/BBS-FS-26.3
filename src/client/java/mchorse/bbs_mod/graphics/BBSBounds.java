package mchorse.bbs_mod.graphics;

import java.util.function.Consumer;

import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Axis aligned bounds accumulator used by the BBS2 geometry pipeline when it needs
 * the corners of a batch for sorting or picking.
 */
public final class BBSBounds implements Consumer<Vector3fc>
{
    private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
    private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);

    public static void visit(Matrix4fc transform, float x1, float y1, float z1, float x2, float y2, float z2, Consumer<Vector3fc> output)
    {
        Vector3f point = new Vector3f();

        for (int i = 0; i < 8; i++)
        {
            point.set((i & 1) == 0 ? x1 : x2, (i & 2) == 0 ? y1 : y2, (i & 4) == 0 ? z1 : z2).mulPosition(transform);

            output.accept(point);
        }
    }

    @Override
    public void accept(Vector3fc point)
    {
        if (Float.isFinite(point.x()) && Float.isFinite(point.y()) && Float.isFinite(point.z()))
        {
            this.min.min(point);
            this.max.max(point);
        }
    }

    public Vector3fc[] corners()
    {
        if (!this.min.isFinite())
        {
            return new Vector3fc[0];
        }

        Vector3fc[] points = new Vector3fc[8];

        for (int i = 0; i < points.length; i++)
        {
            points[i] = new Vector3f((i & 1) == 0 ? this.min.x : this.max.x, (i & 2) == 0 ? this.min.y : this.max.y, (i & 4) == 0 ? this.min.z : this.max.z);
        }

        return points;
    }
}
