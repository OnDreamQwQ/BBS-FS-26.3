package mchorse.bbs_mod.graphics.shader;

import java.nio.ByteBuffer;

import org.joml.Matrix3fc;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.joml.Vector4fc;

/**
 * One named member of a BBS shader uniform block. Values are kept as raw int bits so the
 * block can be uploaded as packed std140 data.
 */
public final class BBSUniform
{
    private final String name;
    private final Type type;
    private final int[] values;

    public static BBSUniform floats(String name, float... values)
    {
        Type type = switch (values.length)
        {
            case 1 -> Type.FLOAT;
            case 2 -> Type.VEC2;
            case 3 -> Type.VEC3;
            case 4 -> Type.VEC4;
            default -> throw new IllegalArgumentException("Invalid uniform vector size: " + values.length);
        };

        BBSUniform uniform = new BBSUniform(name, type);

        uniform.set(values);

        return uniform;
    }

    public static BBSUniform integer(String name, int value)
    {
        BBSUniform uniform = new BBSUniform(name, Type.INT);

        uniform.set(value);

        return uniform;
    }

    public static BBSUniform matrix(String name, float... values)
    {
        Type type = switch (values.length)
        {
            case 9 -> Type.MAT3;
            case 16 -> Type.MAT4;
            default -> throw new IllegalArgumentException("Invalid uniform matrix size: " + values.length);
        };

        BBSUniform uniform = new BBSUniform(name, type);

        uniform.set(values);

        return uniform;
    }

    private BBSUniform(String name, Type type)
    {
        this.name = name;
        this.type = type;
        this.values = new int[type.components];
    }

    public String name()
    {
        return this.name;
    }

    public Type type()
    {
        return this.type;
    }

    public void set(int value)
    {
        if (this.type == Type.INT)
        {
            this.values[0] = value;
        }
        else
        {
            this.set(new float[] {value});
        }
    }

    public void set(float... values)
    {
        if (this.type == Type.INT || values.length != this.values.length)
        {
            throw new IllegalArgumentException("Invalid value for uniform " + this.name + " (" + this.type + ")");
        }

        for (int i = 0; i < values.length; i++)
        {
            this.values[i] = Float.floatToRawIntBits(values[i]);
        }
    }

    public void set(Matrix3fc matrix)
    {
        if (this.type != Type.MAT3)
        {
            throw new IllegalArgumentException("Expected a mat3 uniform: " + this.name);
        }

        this.set(matrix.get(new float[9]));
    }

    public void set(Matrix4fc matrix)
    {
        if (this.type != Type.MAT4)
        {
            throw new IllegalArgumentException("Expected a mat4 uniform: " + this.name);
        }

        this.set(matrix.get(new float[16]));
    }

    public void set(Vector3fc vector)
    {
        this.set(vector.x(), vector.y(), vector.z());
    }

    public void set(Vector4fc vector)
    {
        this.set(vector.x(), vector.y(), vector.z(), vector.w());
    }

    public void write(ByteBuffer buffer, int offset)
    {
        for (int i = 0; i < this.values.length; i++)
        {
            int componentOffset = this.type == Type.MAT3 ? (i / 3 * 4 + i % 3) * 4 : i * 4;

            buffer.putInt(offset + componentOffset, this.values[i]);
        }
    }

    public enum Type
    {
        INT(1, 4, 4),
        FLOAT(1, 4, 4),
        VEC2(2, 8, 8),
        VEC3(3, 16, 12),
        VEC4(4, 16, 16),
        MAT3(9, 16, 48),
        MAT4(16, 16, 64);

        public final int components;
        public final int alignment;
        public final int size;

        Type(int components, int alignment, int size)
        {
            this.components = components;
            this.alignment = alignment;
            this.size = size;
        }
    }
}
