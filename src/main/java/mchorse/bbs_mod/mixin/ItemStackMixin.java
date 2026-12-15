package mchorse.bbs_mod.mixin;

import net.minecraft.world.item.ItemStack;
import mchorse.bbs_mod.BBSCommands;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.item.UseBlockItemActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Records item use into the action system.
 *
 * <p>26.3 renamed {@code ItemStack#useOnBlock(UseOnContext)} to {@code useOn(UseOnContext)}.
 * The old name compiled and never fired: block placements simply stopped being recorded,
 * with nothing in the log.
 */
@Mixin(ItemStack.class)
public class ItemStackMixin
{
    @Inject(method = "use", at = @At("HEAD"))
    public void onUse(Level world, Player user, InteractionHand hand, CallbackInfoReturnable<InteractionResult> info)
    {
        if (user instanceof ServerPlayer player)
        {
            BBSMod.getActions().addAction(player, () ->
            {
                UseItemActionClip clip = new UseItemActionClip();

                clip.itemStack.set(user.getItemInHand(hand).copy());
                clip.hand.set(hand == InteractionHand.MAIN_HAND);

                return clip;
            });
        }
    }

    @Inject(method = "useOn", at = @At("HEAD"))
    public void onUseOnBlock(UseOnContext context, CallbackInfoReturnable<InteractionResult> info)
    {
        if (context.getPlayer() instanceof ServerPlayer player)
        {
            BBSMod.getActions().addAction(player, () ->
            {
                UseBlockItemActionClip clip = new UseBlockItemActionClip();

                clip.hit.setHitResult(context);
                clip.itemStack.set(context.getItemInHand().copy());
                clip.hand.set(context.getHand() == InteractionHand.MAIN_HAND);

                return clip;
            });
        }
    }
}
