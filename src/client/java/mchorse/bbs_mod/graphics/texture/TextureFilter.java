/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.api.textures.FilterMode;

public enum TextureFilter {
    NEAREST(FilterMode.NEAREST, 9728),
    LINEAR(FilterMode.LINEAR, 9729);

    public final FilterMode mode;
    public final int gl;

    private TextureFilter(FilterMode mode, int gl) {
        this.mode = mode;
        this.gl = gl;
    }

    public boolean isLinear() {
        return this == LINEAR;
    }
}

