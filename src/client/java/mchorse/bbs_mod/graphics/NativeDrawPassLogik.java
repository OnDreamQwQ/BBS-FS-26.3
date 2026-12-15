package mchorse.bbs_mod.graphics;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;

/**
 * The engine's own solid pass, lent to BBS for the duration of one {@code executeSolid} call.
 *
 * <p>Ported from the BBS2 tree ({@code com/afrobama/blendertransform/NativeDrawPassLogik}); the
 * Vulkan fastpath ({@code Tier2hInstancedDraw}) is omitted because that layer was not ported.</p>
 *
 * <h2>Why the scope must live exactly this long</h2>
 *
 * <p>26.3 runs the world inside a single FrameGraph pass. Both backends already have that pass
 * open when {@code LevelRenderer#executeSolid} runs, so BBS must <em>borrow</em> it instead of
 * opening its own: a second pass there is rejected before any model geometry reaches the
 * backend.</p>
 *
 * <p>{@code LevelRenderEvents.AFTER_SOLID_FEATURES} is fired by Fabric <b>inside</b>
 * {@code LevelRenderer#executeSolid}: the injector sits at
 * {@code @At(value = "INVOKE", target = "...FeatureRenderDispatcher$PreparedFrame;executeSolid(RenderPass)V", shift = AFTER)}
 * in {@code net.fabricmc.fabric.mixin.client.rendering.LevelRendererMixin}. Verified with
 * {@code javap -p -c} against fabric-api 0.169.0+26.3 (fabric-rendering-v1 27.3.4). That is why
 * the try-with-resources below covers the whole BBS world draw: closing the scope here is
 * <em>not</em> the reason a draw could not borrow. Do not "fix" this by leaving the scope open —
 * an unclosed scope keeps a dead pass registered after the engine closed it, and the next
 * different-target draw (editor preview, pick pass) then fails the
 * {@code DrawPassLease.open} guard instead of borrowing.</p>
 */
public final class NativeDrawPassLogik
{
    private NativeDrawPassLogik()
    {}

    /**
     * Called from {@code LevelRenderer#submitFeatures} HEAD, once per frame before any pass
     * exists.
     */
    public static void beginNativeFrame()
    {
        /* TODO(bbs2): the BBS2 counterpart arms Tier2hInstancedDraw here. That instanced fastpath
         * has not been ported, so there is nothing to reset per frame yet. */
    }

    /**
     * Wraps {@code LevelRenderer#executeSolid}: registers the engine's pass with
     * {@link NativeDrawPassScope} so every {@code DrawPassLease.open} inside it borrows, then
     * releases it when the engine's pass is finished.
     */
    private static final java.util.concurrent.atomic.AtomicBoolean ERSTE = new java.util.concurrent.atomic.AtomicBoolean();

    public static void executeSolid(ChunkSectionsToRender sections,
        FeatureRenderDispatcher.PreparedFrame prepared, RenderPass pass, Operation<Void> original)
    {
        /* LevelRenderer.render imports GameRenderer.mainRenderTarget into the framegraph; its
         * opaque pass uses that same colour+depth pair in 26.3, and ModelVAORenderer picks the
         * same views for a world draw (Zeichenziel/PickZiel are null in the world path). */
        if (ERSTE.compareAndSet(false, true)) System.out.println("[BBS-LOGIK] executeSolid entered");
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();

        try (NativeDrawPassScope scope = NativeDrawPassScope.enter(pass,
            target.getColorTextureView(), target.getDepthTextureView()))
        {
            original.call(sections, prepared, pass);
            /* No QueueDispatch flush here: replaying a private prepared frame inside the engine's pass
             * uploads the staged buffer with the command encoder, which 26.3 refuses while a pass is open
             * ("Close the existing render pass before performing additional commands"). The reference does
             * no flush here either - world submissions go through COLLECT_SUBMITS into the engine's own
             * collector (BBSModClient), and anything that still parks here is replayed by
             * WorldRendererMixin#onRenderWorldEnd after the pass closed. */
        }
    }
}
