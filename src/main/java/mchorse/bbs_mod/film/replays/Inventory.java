package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The player's inventory as it was during a recording, kept on the {@link mchorse.bbs_mod.film.Film}
 * so playback (and the take's replay) can hand the exact stacks back.
 *
 * <p>Copied from the reference tree
 * ({@code bbs244_sources/mchorse/bbs_mod/film/replays/Inventory.java}). It is a raw
 * {@link BaseValue} rather than a value group: the payload is one list of item stacks, and
 * {@code fromData}/{@code toData} already are the whole contract.</p>
 */
public class Inventory extends BaseValue
{
    private List<ItemStack> stacks = new ArrayList<>();

    public Inventory(String id)
    {
        super(id);
    }

    public List<ItemStack> getStacks()
    {
        return Collections.unmodifiableList(this.stacks);
    }

    public void fromPlayer(Player player)
    {
        this.stacks.clear();

        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
        {
            this.stacks.add(player.getInventory().getItem(i).copy());
        }
    }

    public static void applyToPlayer(Player player, ListType list)
    {
        if (list == null)
        {
            return;
        }

        int size = Math.min(list.size(), player.getInventory().getContainerSize());

        for (int i = 0; i < size; i++)
        {
            ItemStack stack = KeyframeFactories.ITEM_STACK.fromData(list.get(i));

            player.getInventory().setItem(i, stack == null ? ItemStack.EMPTY : stack);
        }
    }

    @Override
    public BaseType toData()
    {
        ListType data = new ListType();

        for (ItemStack stack : this.stacks)
        {
            if (stack == null)
            {
                stack = ItemStack.EMPTY;
            }

            data.add(KeyframeFactories.ITEM_STACK.toData(stack));
        }

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.stacks.clear();

        if (data.isList())
        {
            ListType list = data.asList();

            for (BaseType type : list)
            {
                ItemStack stack = KeyframeFactories.ITEM_STACK.fromData(type);

                if (stack == null)
                {
                    stack = ItemStack.EMPTY;
                }

                this.stacks.add(stack);
            }
        }
    }
}
