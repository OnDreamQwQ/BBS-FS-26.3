package mchorse.bbs_mod.client.renderer.entity;

import net.minecraft.world.entity.Entity;

/**
 * Reads an entity's network id without taking the frame down.
 *
 * <p>26.3 throws {@link IllegalStateException} from {@code Entity#getId()} until the entity has been
 * added to a level. That happens later than a naive render path assumes: an entity can be submitted for
 * rendering while it is still being placed, and the exception then escapes into vanilla's feature phase
 * ("Extracting render state for an entity in world"). That phase has no try/catch of its own, so the
 * whole extraction aborts and the level stops drawing — on screen the sky is all that is left, because
 * the sky was drawn before the entity loop.</p>
 *
 * <p>{@link System#identityHashCode} is the stand-in: stable for the object's lifetime and never zero,
 * where {@code hashCode()} may be overridden and {@code 0} would collide with real entities.</p>
 */
public final class EntityId
{
    private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private EntityId()
    {}

    /**
     * Prints the complete stack of the first {@link IllegalStateException} seen at a given site.
     *
     * <p>The crash report only ever shows the {@code Caused by} line, which names the message but not the
     * caller, so two rounds were spent guessing where the id is read. One trace ends that.</p>
     */
    public static void reportOnce(String site, IllegalStateException failure)
    {
        if (REPORTED.add(site))
        {
            System.out.println("[BBS id] first IllegalStateException at " + site + " - full stack follows:");

            failure.printStackTrace(System.out);
        }
    }

    /**
     * @return the assigned id, or a stable stand-in while the entity waits for one
     */
    public static int of(Entity entity)
    {
        if (entity == null)
        {
            return 0;
        }

        try
        {
            return entity.getId();
        }
        catch (IllegalStateException unassigned)
        {
            /* Only this exact failure is swallowed: anything else is a real bug and must keep crashing. */
            reportOnce("EntityId.of", unassigned);

            return System.identityHashCode(entity);
        }
    }
}
