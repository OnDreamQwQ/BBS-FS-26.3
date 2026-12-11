package mchorse.bbs_mod.forms.renderers.mob;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;

/**
 * The rig cache, keyed by the {@link EntityModel} INSTANCE.
 *
 * <p>Not by entity class, which is what the mob form used to do: a slim and a wide player are both
 * {@code RemotePlayer} but render through two different {@code PlayerModel}
 * instances, so whichever drew first won the cache and the pose was then written into the other
 * model's parts. Models are per-renderer singletons, so one entry per model is also the smallest
 * the cache can be.</p>
 */
public class MobRigs
{
    private static final Map<EntityModel, MobRig> CACHE = new WeakHashMap<>();

    public static MobRig of(EntityModel model)
    {
        if (model == null)
        {
            return null;
        }

        return CACHE.computeIfAbsent(model, MobRig::new);
    }

    /**
     * The rig of whichever renderer the dispatcher hands this entity to, or null when the entity
     * is not drawn as a living thing at all (a boat, an item frame).
     */
    public static MobRig ofRenderer(Entity entity)
    {
        if (entity == null)
        {
            return null;
        }

        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer)
        {
            return of(renderer.getModel());
        }

        return null;
    }

    public static void clear()
    {
        CACHE.clear();
    }
}
