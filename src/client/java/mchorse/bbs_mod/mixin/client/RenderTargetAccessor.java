/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value={RenderTarget.class})
public interface RenderTargetAccessor {
    @Accessor(value="colorTexture")
    public void bbs$setColorTexture(GpuTexture var1);

    @Accessor(value="colorTextureView")
    public void bbs$setColorTextureView(GpuTextureView var1);

    @Accessor(value="depthTexture")
    public void bbs$setDepthTexture(GpuTexture var1);

    @Accessor(value="depthTextureView")
    public void bbs$setDepthTextureView(GpuTextureView var1);
}

