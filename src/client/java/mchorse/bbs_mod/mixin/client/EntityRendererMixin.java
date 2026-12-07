package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.renderer.IRenderStateEntityHolder;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.MobForm;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin
{
    /**
     * Hide the vanilla name tag while a player morph is being rendered. 1.20 had
     * {@code renderLabelIfPresent(Entity, Component, PoseStack, ...)} on the renderer itself; 26.3
     * splits rendering from state extraction, so the tag is a field on
     * {@code EntityRenderState.nameTag} filled by {@code extractNameTags} and drawn later by
     * {@code submitNameDisplay}. Clearing it during extraction is the equivalent of cancelling the
     * old method: nothing downstream can bring the component back.
     */
    @Inject(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("RETURN"))
    private void bbs$hideMorphNameTag(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo info)
    {
        if (FormUtilsClient.getCurrentForm() instanceof MobForm form && form.isPlayer())
        {
            state.nameTag = null;
        }
    }

    /**
     * Stash the live entity + tickDelta onto the render state so the morph path can recover them
     * (the 1.21.2 render-state split stopped threading the entity through render()).
     * See {@link IRenderStateEntityHolder}.
     */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("RETURN"))
    private void bbs$stashRenderedEntity(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo info)
    {
        if (state instanceof IRenderStateEntityHolder holder)
        {
            holder.bbs$setRenderedEntity(entity, tickDelta);
        }
    }
}