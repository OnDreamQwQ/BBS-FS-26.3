/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.renderpearl.api.textures.AddressMode;

public enum TextureWrap {
    REPEAT(AddressMode.REPEAT, 10497),
    CLAMP_TO_EDGE(AddressMode.CLAMP_TO_EDGE, 33071),
    CLAMP_TO_BORDER(AddressMode.CLAMP_TO_EDGE, 33069);

    public final AddressMode mode;
    public final int gl;

    private TextureWrap(AddressMode mode, int gl) {
        this.mode = mode;
        this.gl = gl;
    }
}

