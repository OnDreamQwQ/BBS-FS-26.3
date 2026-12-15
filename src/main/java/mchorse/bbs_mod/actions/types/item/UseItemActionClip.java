package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.ItemUsePlayback;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class UseItemActionClip extends ItemActionClip
{
    public UseItemActionClip() { recorded(); }

    /**
     * What the recording measured about this item use: which lifecycle phase it caught, how many
     * ticks it ran, the food level it started from and the projectile a shot spawned. Older
     * recordings (and hand-made clips) have none of it and play back the plain {@code use} path.
     */
    public RecordedItemUse recorded()
    {
        if (get("item_use") instanceof RecordedItemUse data) return data;
        var data = new RecordedItemUse();
        add(data);
        return data;
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        try
        {
            this.applyPositionRotation(player, replay, tick);
            ItemUsePlayback.apply(this, actor, player);
        }
        finally
        {
            /* Both hands come back whatever the playback left in them: the fake player is shared by
             * every clip of the film, so a eaten apple must not stay in its hand. */
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, off);
        }
    }

    @Override
    protected Clip create()
    {
        return new UseItemActionClip();
    }
}
