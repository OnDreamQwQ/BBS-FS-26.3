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
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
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

        /* ref's dispatch order, verbatim (EntitaetVersandLogik#gezeichnet): players first, because
         * renderLivingEntity would accept a player too but without its player-only parts (arms,
         * skin layers). hurtTime/deathTime feed the red hit overlay; dropping them hides damage. */
        if (!(entity instanceof LivingEntity lebendig))
        {
            return;
        }

        if (lebendig instanceof AbstractClientPlayer spieler
            && MorphRenderer.renderPlayer(spieler, 0F, tickDelta, matrices, queue, state.lightCoords))
        {
            info.cancel();

            return;
        }

        int ueberlagerung = net.minecraft.client.renderer.texture.OverlayTexture.pack(0F, lebendig.hurtTime > 0 || lebendig.deathTime > 0);

        if (MorphRenderer.renderLivingEntity(lebendig, 0F, tickDelta, matrices, queue, state.lightCoords, ueberlagerung))
        {
            info.cancel();
        }    }
}
