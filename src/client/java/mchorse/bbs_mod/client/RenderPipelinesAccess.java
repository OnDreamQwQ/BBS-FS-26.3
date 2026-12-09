package mchorse.bbs_mod.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;

import java.lang.reflect.Field;

/**
 * Access to vanilla render-pipeline snippets that 26.3 keeps private.
 *
 * <p>26.3 exposes only a handful of snippets publicly ({@code OIT_*}, {@code POST_PROCESSING_SNIPPET},
 * {@code GLINT_*}, {@code ANIMATE_SPRITE_SNIPPET}); the one BBS seeds its debug-style pipelines from is
 * {@code pkg.RenderPipelines.DEBUG_FILLED_SNIPPET} — private, and <em>not</em> named
 * {@code DEBUG_FILLED_BOX_SNIPPET} (that name belongs to the RenderPipeline, the snippet drops "BOX").</p>
 *
 * <p>Why reflection and not an access widener: {@code bbs.accesswidener} is a v2 <em>named</em> file, while
 * Loom's {@code accessWidenerPath} only accepts the official namespace, so AW never applied in this project
 * (this is the same reason {@code RenderTypeFactory} reads its targets reflectively). Do not replace this
 * with an AW line — it would silently do nothing.</p>
 *
 * <p>There is deliberately <b>no fallback</b> to an empty snippet: a snippet carries the shaders and bind
 * groups, so an empty one produces a pipeline without a shader and the failure surfaces far from here.</p>
 */
public final class RenderPipelinesAccess
{
    /** {@code RenderPipelines.DEBUG_FILLED_SNIPPET} — private in 26.3, hence the reflection above. */
    public static final RenderPipeline.Snippet DEBUG_FILLED_SNIPPET =
        readStatic(RenderPipelines.class, "DEBUG_FILLED_SNIPPET");

    private RenderPipelinesAccess()
    {}

    private static <T> T readStatic(Class<?> owner, String name)
    {
        try
        {
            Field field = owner.getDeclaredField(name);

            field.setAccessible(true);

            return (T) field.get(null);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("BBS: 26.3 moved or renamed " + owner.getName() + "." + name
                + " — RenderPipelinesAccess needs updating", e);
        }
    }

    /**
     * Register a custom pipeline with vanilla's pipeline cache.
     *
     * <p>26.3 resolves every {@code RenderType} through {@code RenderSystem.getCompiledPipeline(pipeline)}, which
     * looks the pipeline up in {@code RenderPipelines}' cache and throws {@code Failed to find or load pipeline
     * bbs:pipeline/model} for anything that was only {@code build()} and never registered. Reference builds (CML 3.0,
     * BBS 2.4.4) wrap every custom pipeline in {@code RenderPipelines.register(...)} for exactly this reason; the
     * method is private, so it goes through reflection here - same lever as {@link #DEBUG_FILLED_SNIPPET}.</p>
     */
    public static RenderPipeline register(RenderPipeline pipeline)
    {
        try
        {
            if (REGISTER == null)
            {
                REGISTER = RenderPipelines.class.getDeclaredMethod("register", RenderPipeline.class);
                REGISTER.setAccessible(true);
            }

            return (RenderPipeline) REGISTER.invoke(null, pipeline);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("BBS: 26.3 moved or renamed RenderPipelines.register(RenderPipeline) - "
                + "custom bbs:pipeline/* layers cannot be created without it", e);
        }
    }

    private static java.lang.reflect.Method REGISTER;
}
