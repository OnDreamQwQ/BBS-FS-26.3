/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.VertexConsumer;

public class DelegatingVertexConsumer
implements VertexConsumer {
    protected final VertexConsumer consumer;

    public DelegatingVertexConsumer(VertexConsumer consumer) {
        this.consumer = consumer;
    }

    public VertexConsumer setColor(int color) {
        return this.setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24 & 0xFF);
    }

    public VertexConsumer addVertex(float x, float y, float z) {
        if (this.consumer != null) {
            this.consumer.addVertex(x, y, z);
        }
        return this;
    }

    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        if (this.consumer != null) {
            this.consumer.setColor(red, green, blue, alpha);
        }
        return this;
    }

    public VertexConsumer setUv(float u, float v) {
        if (this.consumer != null) {
            this.consumer.setUv(u, v);
        }
        return this;
    }

    public VertexConsumer setUv1(int u, int v) {
        if (this.consumer != null) {
            this.consumer.setUv1(u, v);
        }
        return this;
    }

    public VertexConsumer setUv2(int u, int v) {
        if (this.consumer != null) {
            this.consumer.setUv2(u, v);
        }
        return this;
    }

    public VertexConsumer setUv3(float u, float v) {
        if (this.consumer != null) {
            this.consumer.setUv3(u, v);
        }
        return this;
    }

    public VertexConsumer setNormal(float x, float y, float z) {
        if (this.consumer != null) {
            this.consumer.setNormal(x, y, z);
        }
        return this;
    }

    public VertexConsumer setLineWidth(float width) {
        if (this.consumer != null) {
            this.consumer.setLineWidth(width);
        }
        return this;
    }
}

