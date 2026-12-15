package mchorse.bbs_mod.actions.types.blocks;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.mc.ValueBlockState;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

public class PlaceBlockActionClip extends BlockActionClip
{
    public final ValueBlockState state = new ValueBlockState("state");
    public final ValueBoolean drop = new ValueBoolean("drop", false);

    public PlaceBlockActionClip()
    {
        super();

        this.add(this.state);
        this.add(this.drop);
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        BlockPos pos = new BlockPos(this.x.get(), this.y.get(), this.z.get());

        if (this.state.get().getBlock() == Blocks.AIR)
        {
            /* A bed breaks as two halves and only one of them drops: destroying the placed half with
             * the player's own instabuild flag off asks vanilla for the pair behaviour instead of
             * leaving the other half behind (owner, 2026-10-14: beds left a ghost half). */
            BlockState previous = player.level().getBlockState(pos);

            if (!this.drop.get() && previous.getBlock() instanceof AbstractBedBlock)
            {
                boolean creative = player.getAbilities().instabuild;

                try
                {
                    player.getAbilities().instabuild = true;
                    previous.getBlock().playerWillDestroy(player.level(), pos, previous, player);
                }
                finally
                {
                    player.getAbilities().instabuild = creative;
                }
            }

            player.level().destroyBlock(pos, this.drop.get());
        }
        else
        {
            player.level().setBlockAndUpdate(pos, this.state.get());

            /* Laying a bed's foot reports the pair to that very block, which is what puts the head
             * half down at all; without this a placed bed is a headless foot (ref parity). */
            if (this.state.get().getBlock() instanceof AbstractBedBlock bed
                && this.state.get().getValue(AbstractBedBlock.PART) == BedPart.FOOT)
            {
                bed.setPlacedBy(player.level(), pos, this.state.get(), player, new ItemStack(bed));
            }
        }
    }

    @Override
    protected Clip create()
    {
        return new PlaceBlockActionClip();
    }
}
