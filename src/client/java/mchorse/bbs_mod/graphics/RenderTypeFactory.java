package mchorse.bbs_mod.graphics;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 26.3 removed the public Layer/RenderType factory: {@code RenderType#create(String, RenderSetup)} and the
 * constructor are both package-private, so a mod cannot build a layer for its own pipeline from the outside.
 *
 * <p>This used to be a reflective shim. It is now a direct call, because {@code src/main/resources/bbs.aw.min}
 * widens exactly those two members (official namespace, which is what loom demands for 26.3). If someone ever
 * removes those entries, this class stops compiling instead of failing at runtime with an
 * {@code IllegalAccessError} in the middle of a frame — that is the point of widening instead of reflecting.</p>
 *
 * <p>Verified with javap against 26.3:
 * {@code static RenderType create(String, RenderSetup)} and
 * {@code private RenderType(String, RenderSetup)}.</p>
 */
public final class RenderTypeFactory
{
    /** Same semantics as vanilla's package-private {@code RenderType.create(String, RenderSetup)}. */
    public static RenderType create(String name, RenderSetup setup)
    {
        return RenderType.create(name, setup);
    }

    private RenderTypeFactory()
    {}
}