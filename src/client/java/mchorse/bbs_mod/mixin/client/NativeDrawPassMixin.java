package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import mchorse.bbs_mod.graphics.NativeDrawPassScope;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the engine's own solid pass available to BBS callbacks without claiming ownership.
 *
 * <p>26.3 runs the world inside a single FrameGraph pass and both backends already have that pass
 * open when {@code AFTER_SOLID_FEATURES} invokes BBS; opening another pass there is rejected before
 * any model geometry reaches the backend. Ported from the BBS2 tree
 * ({@code mchorse/bbs_mod/mixin/client/NativeDrawPassMixin} +
 * {@code com/afrobama/blendertransform/NativeDrawPassLogik#executeSolid}), with the Vulkan
 * fastpath omitted because that layer was not ported.</p>
 */
@Mixin(LevelRenderer.class)
public abstract class NativeDrawPassMixin
{
    @Inject(method = "submitFeatures", at = @At("HEAD"))
    private void bbs$beginNativeCapture(CallbackInfo info) throws Throwable
    {
        /* The BBS2 counterpart also armed Tier2hInstancedDraw here; that fastpath is not ported. */
    }

    @WrapMethod(method = "executeSolid")
    private void bbs$existingSolidPass(ChunkSectionsToRender sections,
        FeatureRenderDispatcher.PreparedFrame prepared, RenderPass pass, Operation<Void> original)
    {
        /* LevelRenderer.render imports GameRenderer.mainRenderTarget into the framegraph; its opaque
         * pass uses that same color+depth pair in 26.3. Both backends already have this pass open when
         * AFTER_SOLID_FEATURES invokes BBS; opening another pass there is rejected before any model
         * geometry reaches the backend. */
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();

        /* Keep the scope OPEN past this method: 26.3 keeps the framegraph pass alive until the
         * feature phase finishes, and AFTER_SOLID_FEATURES is where BBS submits models. Closing it
         * here was the reason every model draw had to open its own (clear-carrying) pass. */
        NativeDrawPassScope.enter(pass, target.getColorTextureView(), target.getDepthTextureView());
        original.call(sections, prepared, pass);
    }
}
