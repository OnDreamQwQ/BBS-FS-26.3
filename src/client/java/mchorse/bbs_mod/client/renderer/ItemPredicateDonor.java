package mchorse.bbs_mod.client.renderer;
import net.minecraft.world.item.ItemStack;

import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

/**
 * A stand-in entity for vanilla's item model predicates.
 *
 * <p>A drawn bow, a blocking shield and a charged crossbow are different MODELS,
 * picked by predicates that ask an entity whether it is using this very stack.
 * A film's actor is no such entity - it never uses anything - so the predicates
 * get answered from the film's data instead, through this one.</p>
 */
public class ItemPredicateDonor
{
    private static Donor donor;

    /**
     * An entity that reports "using this stack, this much time left" so that
     * vanilla's model predicates (bow pull, crossbow pulling/charged, shield
     * blocking, trident throwing) pick the right model. The predicates compare
     * the active stack by identity, so the caller must hand in the very
     * instance it renders.
     */
    public static LivingEntity get(ItemStack stack, ItemUsePose.Use use)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null || stack.isEmpty())
        {
            return null;
        }

        if (donor == null || donor.level() != mc.level)
        {
            donor = new Donor(mc.level, 0D, 0D, 0D);

            donor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            donor.startUsingItem(InteractionHand.MAIN_HAND);

            /* setCurrentHand only raises the "using item" flag on the SERVER
             * (its isClient branch skips setLivingFlag - 1.20.4 bytecode), and
             * the bow's "pulling", the shield's "blocking" and the trident's
             * "throwing" predicates all demand that flag: without it the bow
             * never bends and never shows its arrow. Raise it by hand, once -
             * on the client nothing ever lowers it again. */
            donor.bbs$markUsing();
        }

        donor.bbs$setUse(stack, Math.max(0, Math.round(ItemUsePose.maxUseTime(stack, use.user()) - use.elapsed())));

        return donor;
    }

    /**
     * 26.3 made the "in use" state and the active-use stack protected/protected-field only:
     * {@code setLivingFlag} -> {@code setLivingEntityFlag} (protected), {@code setCurrentHand} ->
     * {@code startUsingItem}, and {@code useItem}/{@code useItemRemaining} are still protected
     * fields. A sibling subclass is the honest way in — no mixin, no faked public API.
     */
    private static class Donor extends ArmorStand
    {
        Donor(net.minecraft.world.level.Level level, double x, double y, double z)
        {
            super(level, x, y, z);
        }

        /** LIVING_ENTITY_FLAG_IS_USING == 1: what "pulling/blocking/throwing" predicates demand. */
        void bbs$markUsing()
        {
            this.setLivingEntityFlag(1, true);
        }

        void bbs$setUse(ItemStack stack, int remaining)
        {
            this.useItem = stack;
            this.useItemRemaining = remaining;
        }
    }
}
