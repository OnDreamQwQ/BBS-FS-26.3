package mchorse.bbs_mod.settings.values.mc;
import net.minecraft.world.item.ItemStack;
import mchorse.bbs_mod.BBSCommands;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.world.InteractionHand;

public class ValueItemStack extends BaseKeyframeFactoryValue<ItemStack>
{
    public ValueItemStack(String id)
    {
        super(id, KeyframeFactories.ITEM_STACK, ItemStack.EMPTY);
    }
}
