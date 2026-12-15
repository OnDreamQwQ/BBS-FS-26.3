package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Which stack a body is using and how much of the use is left, answered from
 * the film while the player's own body is being drawn.
 *
 * <p>{@code ItemInHandRenderer} gates the whole use animation on
 * {@code isUsingItem() && getUseItemRemainingTicks() > 0 && getActiveHand() == hand},
 * and the bow / crossbow / shield / trident model predicates ask for the active
 * stack by identity. The first two of those the player answers itself - see
 * {@link ClientPlayerEntityFilmUseMixin}; these two it inherits, so they are
 * answered here.</p>
 *
 * <p>26.3 renamed {@code getActiveItem} to {@code getUseItem}. Both targets return a
 * value, so the handlers take {@code CallbackInfoReturnable}: a {@code CallbackInfo} on a
 * non-void target is an "Invalid descriptor" at class load, and a cancellable handler that
 * never calls {@code setReturnValue} would leave the vanilla value in place - the use
 * animation would silently keep answering for the real player instead of the film.</p>
 */
@Mixin(LivingEntity.class)
public class LivingEntityFilmUseMixin
{
    @Inject(method = "getUseItem", at = @At("HEAD"), cancellable = true)
    private void bbsFilmGetActiveItem(CallbackInfoReturnable<ItemStack> info)
    {
        if (LivePlayerItemUse.answersFor((LivingEntity) (Object) this))
        {
            info.setReturnValue(LivePlayerItemUse.getStack());
        }
    }

    @Inject(method = "getUseItemRemainingTicks", at = @At("HEAD"), cancellable = true)
    private void bbsFilmGetItemUseTimeLeft(CallbackInfoReturnable<Integer> info)
    {
        if (LivePlayerItemUse.answersFor((LivingEntity) (Object) this))
        {
            info.setReturnValue(LivePlayerItemUse.getTimeLeft());
        }
    }
}
