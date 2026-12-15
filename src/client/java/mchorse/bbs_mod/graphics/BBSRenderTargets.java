/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import mchorse.bbs_mod.mixin.client.RenderTargetAccessor;

public final class BBSRenderTargets
implements AutoCloseable {
    private final Map<RenderTarget, RenderTarget> targets = new IdentityHashMap<RenderTarget, RenderTarget>();
    private final List<RenderTarget> active = new ArrayList<RenderTarget>();

    public static void swap(RenderTarget first, RenderTarget second) {
        int width = first.width;
        int height = first.height;
        GpuTexture color = first.getColorTexture();
        GpuTextureView colorView = first.getColorTextureView();
        GpuTexture depth = first.getDepthTexture();
        GpuTextureView depthView = first.getDepthTextureView();
        BBSRenderTargets.set(first, second.width, second.height, second.getColorTexture(), second.getColorTextureView(), second.getDepthTexture(), second.getDepthTextureView());
        BBSRenderTargets.set(second, width, height, color, colorView, depth, depthView);
    }

    private static void set(RenderTarget target, int width, int height, GpuTexture color, GpuTextureView colorView, GpuTexture depth, GpuTextureView depthView) {
        RenderTargetAccessor accessor = (RenderTargetAccessor)target;
        target.width = width;
        target.height = height;
        accessor.bbs$setColorTexture(color);
        accessor.bbs$setColorTextureView(colorView);
        accessor.bbs$setDepthTexture(depth);
        accessor.bbs$setDepthTextureView(depthView);
    }

    public void begin(RenderTarget target, int width, int height) {
        GpuFormat depth;
        if (this.active.contains(target)) {
            throw new IllegalStateException("Export target is already active");
        }
        RenderTarget replacement = this.targets.get(target);
        GpuFormat color = target.getColorTexture() == null ? null : target.getColorTexture().getFormat();
        GpuFormat gpuFormat = depth = target.getDepthTexture() == null ? null : target.getDepthTexture().getFormat();
        if (replacement == null || replacement.width != width || replacement.height != height || (replacement.getColorTexture() == null ? null : replacement.getColorTexture().getFormat()) != color || (replacement.getDepthTexture() == null ? null : replacement.getDepthTexture().getFormat()) != depth) {
            /* RenderTarget is abstract since 26.x, so BBS2 instantiates it through an empty
             * anonymous subclass; CFR flattened that into an uninstantiable `new RenderTarget`. */
            RenderTarget created = new RenderTarget("BBS export", color, depth) {};
            try {
                created.createBuffers(width, height);
            }
            catch (Error | RuntimeException e) {
                created.destroyBuffers();
                throw e;
            }
            if (replacement != null) {
                replacement.destroyBuffers();
            }
            replacement = created;
            this.targets.put(target, replacement);
        }
        BBSRenderTargets.swap(target, replacement);
        this.active.add(target);
    }

    public void restore() {
        for (int i = this.active.size() - 1; i >= 0; --i) {
            RenderTarget target = this.active.get(i);
            BBSRenderTargets.swap(target, this.targets.get(target));
        }
        this.active.clear();
    }

    @Override
    public void close() {
        this.restore();
        for (RenderTarget target : this.targets.values()) {
            target.destroyBuffers();
        }
        this.targets.clear();
    }
}

