package mchorse.bbs_mod.mixin.client;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

import mchorse.bbs_mod.client.renderer.IRenderStateEntityHolder;
import mchorse.bbs_mod.client.renderer.MorphRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Morph entry hook (1.21.11 re-port). The original player + mob morph entries
 * (PlayerEntityRendererMixin @Inject render HEAD; EntityRenderDispatcherMixin @WrapOperation of
 * EntityRenderer.render) both targeted the removed immediate-mode render(Entity, ...) signature. In
 * 1.21.2+ AvatarRenderer inherits LivingEntityRenderer.render(state, matrices, queue, camera),
 * so a single HEAD-cancellable inject here covers BOTH players (Morph) and selector mobs
 * (SelectorOwner).
 *
 * <p>render() is a BUILD phase (it only enqueues into the SubmitNodeCollector; the GL draw
 * happens later at flush), so the BBS immediate form pipeline cannot draw correctly here. Instead we
 * SNAPSHOT the camera-relative pose + suppress the vanilla render, then {@link MorphRenderer} draws
 * the queued forms in LevelRenderEvents.AFTER_ENTITIES (where the camera model-view is still active —
 * the same proven context as replay/film forms).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMorphMixin
{
    @Inject(
        method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/PoseStack;Lnet/minecraft/client/render/command/SubmitNodeCollector;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void bbs$onRenderMorph(LivingEntityRenderState state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo info)
    {
        if (!(state instanceof IRenderStateEntityHolder holder))
        {
            return;
        }

        Entity entity = holder.bbs$getRenderedEntity();

        if (entity == null)
        {
            return;
        }

        float tickDelta = holder.bbs$getRenderedTickDelta();

        if (entity instanceof AbstractClientPlayer player)
        {
            /* TODO(26.3): int overlay = LivingEntityRenderer.getOverlay(state, 0F); */

            if (MorphRenderer.collectPlayer(player, matrices, state.light, overlay, tickDelta, state))
            {
                info.cancel();
            }
        }
        else if (entity instanceof LivingEntity living)
        {
            float counter = ((LivingEntityRendererInvoker) (Object) this).bbs$getAnimationCounter(state);
            /* TODO(26.3): int overlay = LivingEntityRenderer.getOverlay(state, counter); */

            if (MorphRenderer.collectLivingEntity(living, matrices, state.light, overlay, tickDelta, state))
            {
                info.cancel();
            }
        }
    }
}
