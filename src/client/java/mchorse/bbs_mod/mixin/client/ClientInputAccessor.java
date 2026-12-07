package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 26.3 moved {@code keyPresses} and {@code moveVector} from {@code KeyboardInput} down to
 * {@link ClientInput}. {@code KeyboardInput} declares neither, so a {@code @Shadow} there has
 * nothing to match; the write goes through an accessor on the class that owns the field.
 */
@Mixin(ClientInput.class)
public interface ClientInputAccessor
{
    @Accessor("moveVector")
    void bbs$setMoveVector(Vec2 moveVector);
}
