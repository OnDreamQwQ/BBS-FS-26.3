package mchorse.bbs_mod.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Vanilla's entity flags are tracked data, which is what makes a client act on them - it's the
 * reason a played back actor sprints with particles rather than just moving fast. Gliding has
 * no public setter, only a flag, so a replay needs the raw one to spread an actor's wings.
 *
 * <p>26.3 renamed {@code setFlag/getFlag} to {@code setSharedFlag/getSharedFlag} (the same
 * index table, still {@code protected}); the accessor keeps its BBS name so no call site had
 * to move with it.</p>
 *
 * <p>An interface mixin may hold nothing but methods - a constant is a field, and mixin refuses
 * the whole class over one - so the flag's index lives on
 * {@link mchorse.bbs_mod.forms.entities.EntityState} instead.</p>
 */
@Mixin(Entity.class)
public interface EntityInvoker
{
    @Invoker("setSharedFlag")
    public void bbs$setFlag(int index, boolean value);
}
