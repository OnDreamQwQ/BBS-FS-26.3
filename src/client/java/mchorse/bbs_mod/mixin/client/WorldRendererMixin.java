package mchorse.bbs_mod.mixin.client;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.renderers.utils.FramebufferDebug;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.ui.utils.Gizmo;

@Mixin(LevelRenderer.class)
public class WorldRendererMixin
{
    /* 1.21.11 renamed and privatized the outlines framebuffer field. */
    @Shadow
    private com.mojang.blaze3d.pipeline.RenderTarget entityOutlineTarget;

    /* Deferred form translucency spans the frame: forms enqueue their translucent pass while
     * entities render, and the queue flushes at the end of LevelRenderEvents.AFTER_ENTITIES (see
     * BBSModClient), right after the last form has drawn. The RETURN hook here is the safety net
     * for anything that draws a form later in the frame — the flush deactivates the queue, so
     * whichever of the two runs first owns the replay and the other is a no-op. */
    @Inject(method = "render", at = @At("HEAD"))
    public void onRenderWorldStart(CallbackInfo info)
    {
        FormTranslucentQueue.begin();
        FramebufferDebug.newFrame();

        /* Gizmo is a singleton and its lastRenderMatrix is consumed later in this frame's GUI
         * pass. Clearing at the frame boundary keeps a placement from an editor that is no
         * longer on screen (or a frame where nothing placed the gizmo) from being drawn again
         * at its stale world position/orientation. */
        Gizmo.INSTANCE.forgetPlacement();

        /* A panel rect left in Zeichenbereich by the last frame's GUI phase would be applied as a
         * scissor to the borrowed level pass (DrawPassLease.open -> PassScissorState), cropping
         * every world form to that little box: right target, right pose, right vertex count,
         * nothing on screen. Nothing sets it during the world phase, so clear it at the start. */
        mchorse.bbs_mod.graphics.Zeichenbereich.freigeben();

        /* Nothing may create a render pass while this one is open (26.3's level renders inside a
         * single FrameGraph pass), so QueueDispatch parks its nodes until the RETURN below. */
        QueueDispatch.beginLevelPass();

        /* No GUI-pass flag to reset any more: the port's MorphRenderer (ref) draws a morph where the
         * submit happens instead of queueing it for a later world pass, which is what the FS flag
         * existed to work around (see docs/BBS2-RENDER-PORT.md). */

    }

    /* Camera/projection stamp, ref-verbatim (bbs2 reference-bbs2 .../mixin/client/WorldRendererMixin.java:103
     * + com/afrobama/blendertransform/WeltRendererLogik#projektionStempeln): 26.3 keeps the view and the
     * projection in the extracted CameraRenderState, not in any matrix argument. Without this stamp
     * BBSRendering.camera stays IDENTITY, so every picker/gizmo built for the world uses a view-less
     * matrix (U3: handles missing/offset, dragging changes nothing). Copy, never hold the reference -
     * vanilla reuses these state objects. */
    @Inject(method = "render", at = @At("HEAD"))
    private void bbs$stampCamera(com.mojang.blaze3d.resource.GraphicsResourceAllocator allocator,
        boolean bloecke, net.minecraft.client.renderer.state.level.CameraRenderState kamera,
        GpuBufferSlice nebel, org.joml.Vector4f nebelFarbe, boolean himmel, boolean drahtgitter,
        CallbackInfo info)
    {
        if (kamera == null)
        {
            return;
        }

        if (kamera.projectionMatrix != null)
        {
            mchorse.bbs_mod.client.BBSRendering.setWorldProjection(new Matrix4f(kamera.projectionMatrix));
        }

        if (kamera.viewRotationMatrix != null)
        {
            mchorse.bbs_mod.client.BBSRendering.camera.set(kamera.viewRotationMatrix);

            /* The shim that replaced RenderSystem.getModelViewMatrix() was never written, so every
             * world-phase reader saw identity: Gizmo.modelView()/reorientForSpace() and
             * MatrixStackUtils.billboard() (gizmo placement is recorded into lastRenderMatrix here
             * and drawn in the UI pass; the film and model-block gizmos came out without the camera
             * rotation). Hold the live world view for the span of the level render. */
            mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix().set(kamera.viewRotationMatrix);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    public void onRenderWorldEnd(CallbackInfo info)
    {
        FormTranslucentQueue.flush();

        /* The level's pass is closed by now, so this is the first moment a BBS pass may be created. */
        QueueDispatch.endLevelPass();

        /* Nur beim aeusseren render(): ein verschachtelter Level-Durchgang (Zweitkamera, Export,
         * Replay-Ansicht) darf die Aufzeichnung des aeusseren Passes nicht schliessen. */
        if (!QueueDispatch.levelPassOpen())
        {
            /* Replay the parked off-screen flushes, then the frame's main-target nodes. Form meshes
             * submit through FormTranslucentQueue, so nothing has to be closed before this point
             * (WorldMeshLane used to sit here; it had no ref counterpart). */
            QueueDispatch.drainPending();

            /* Back to identity for the UI phase: the form editor and the film picker carry their
             * camera in the pose stack and must not fold a stale world view in. */
            mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix().identity();
        }
    }

    /**
     * Chroma sky: skip the vanilla sky pass so the frame keeps the flat chroma colour that the
     * recorded "clear" pass was fed with (GameRendererMixin substitutes the fog/clear colour
     * argument of {@code LevelRenderer.render} when chroma is enabled).
     *
     * <p>On 1.21.1 this hook cleared the colour buffer by hand at {@code renderSky} HEAD; in the
     * frame-graph world the clear is a recorded pass of its own, so the hook shrinks to cancelling
     * the sky geometry. Terrain hiding moved to {@code SectionRenderStateMixin} (the old
     * {@code renderLayer} chunk hook is gone with the chunk {@code RenderType} pipeline), and the
     * fog UBO is intentionally left alone — terrain, when shown, still fades toward the real fog
     * colour rather than the chroma colour.
     */
    @Inject(method = "addSkyPass(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderSky(FrameGraphBuilder frameGraphBuilder, net.minecraft.client.renderer.state.level.CameraRenderState cameraState, GpuBufferSlice fog, CallbackInfo info)
    {
        if (BBSSettings.chromaSkyEnabled.get())
        {
            info.cancel();
        }
    }

    /**
     * 26.3 replaced the old no-arg resize hook with {@code LevelRenderer#resize(int, int)}; keeping
     * the extra framebuffers in step with the window belongs there now.
     */
    @Inject(method = "resize(II)V", at = @At("RETURN"))
    private void onResized(int width, int height, CallbackInfo info)
    {
        if (this.entityOutlineTarget == null)
        {
            return;
        }

        BBSRendering.resizeExtraFramebuffers();
    }

    /**
     * Ortho frustum widening: substitute the culling projection with the loose ortho frame
     * (20-block lower bound) so ortho frames don't clip sections near the screen edges when
     * zoomed in. On 1.21.1 this was a {@code @ModifyArg} on the {@code GameRenderer.renderWorld}
     * call site of {@code setupFrustum}; in 1.21.11 the method is private and called from inside
     * {@code WorldRenderer.render} (verified against the bytecode: the view matrix is argument 0,
     * the projection argument 1), so the hook moved here. The projection the world actually
     * renders with is substituted separately in {@code GameRendererMixin#onSetWorldProjection}
     * (the UBO upload) and {@code GameRendererMixin#onRenderProjectionArg} (Sodium's chunk capture).
     */
    @ModifyVariable(
        method = {"prepareChunkRenders", "prepareChunkRendersIndirect"},
        at = @At("HEAD"),
        argsOnly = true,
        index = 1
    )
    private Matrix4fc onSetupFrustumProjection(Matrix4fc projection)
    {
        return BBSRendering.getOrthoProjection(
            Minecraft.getInstance().gameRenderer, new Matrix4f(projection), 20F);
    }
}
