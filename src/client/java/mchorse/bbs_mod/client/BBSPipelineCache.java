package mchorse.bbs_mod.client;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import java.lang.reflect.Field;

/**
 * A {@link PipelineCache} that keeps the engine's cache in charge and only steps in when the engine cannot
 * compile a pipeline.
 *
 * <p>Why this exists: 26.3 pre-compiles every registered pipeline through the engine's own
 * {@code ShaderSource}, which resolves {@code bbs:shaders/core/model.vsh} in the reload resource manager and
 * fails with {@code FileNotFoundException} for {@code bbs} resources. The failure is fatal: the render thread
 * throws {@code Failed to find or load pipeline bbs:pipeline/model} the first time such a {@code RenderType}
 * is drawn.</p>
 *
 * <p>So: lookups go to the engine cache first (vanilla pipelines must be compiled by the engine, never by
 * us), and only if it fails do we compile the same pipeline with {@link BBSShaderSource}, which reads the
 * GLSL out of the mod jar. The engine's cache object itself is never replaced - we install this wrapper in
 * front of it via {@code RenderSystem}, so a shader reload that swaps the engine cache must call
 * {@link #install()} again (we do it on the client tick, it is two field reads).</p>
 */
public final class BBSPipelineCache extends PipelineCache
{
    private static Field CURRENT;
    private static Field FALLBACK;

    private final PipelineCache delegate;

    private BBSPipelineCache(GpuDevice device, PipelineCache delegate)
    {
        super(device, BBSShaderSource.INSTANCE);

        this.delegate = delegate;
    }

    @Override
    public CompiledRenderPipeline get(RenderPipeline pipeline)
    {
        /* Ask our own source first for BBS pipelines, and only then the engine. Order matters: the engine
         * cache never stores the failure, so with the reverse order every drawn frame would throw and catch
         * a FileNotFoundException for the same pipeline - a stack trace per frame, on the render thread. */
        if (isBBS(pipeline))
        {
            try
            {
                return super.get(pipeline);
            }
            catch (RuntimeException ignored)
            {
                /* our source could not compile it either - let the engine produce the authoritative error */
            }
        }

        if (this.delegate != null)
        {
            try
            {
                return this.delegate.get(pipeline);
            }
            catch (RuntimeException ignored)
            {
                /* fall through to our own source */
            }
        }

        return super.get(pipeline);
    }

    private static boolean isBBS(RenderPipeline pipeline)
    {
        return pipeline.getLocation().getNamespace().equals("bbs");
    }

    /**
     * Puts a wrapper in front of the engine's current and fallback pipeline caches. Idempotent: a wrapped
     * cache is left alone. Call it after every shader reload (we do it from the client tick).
     */
    private static boolean reportedMissing;

    public static void install()
    {
        GpuDevice device = RenderSystem.getDevice();

        if (device == null)
        {
            return;
        }

        PipelineCache fallback = read(FALLBACK, "fallbackPipelineCache");
        PipelineCache current = read(CURRENT, "currentPipelineCache");

        if (fallback == null && current == null)
        {
            if (!reportedMissing)
            {
                reportedMissing = true;
                System.out.println("[BBS shaders] the engine has no pipeline cache yet - BBS keeps compiling on its own");
            }

            return;
        }

        if (fallback != null && !(fallback instanceof BBSPipelineCache))
        {
            RenderSystem.setFallbackPipelineCache(new BBSPipelineCache(device, fallback));
            System.out.println("[BBS shaders] wrapped the fallback pipeline cache (" + fallback.getClass().getSimpleName() + ")");
        }

        if (current != null && !(current instanceof BBSPipelineCache))
        {
            RenderSystem.setCurrentPipelineCache(new BBSPipelineCache(device, current));
            System.out.println("[BBS shaders] wrapped the current pipeline cache (" + current.getClass().getSimpleName() + ")");
        }
    }

    private static PipelineCache read(Field field, String name)
    {
        if (field == null)
        {
            field = resolve(name);

            if (field == null)
            {
                return null;
            }

            if (name.equals("fallbackPipelineCache"))
            {
                FALLBACK = field;
            }
            else
            {
                CURRENT = field;
            }
        }

        try
        {
            return (PipelineCache) field.get(null);
        }
        catch (IllegalAccessException e)
        {
            return null;
        }
    }

    private static Field resolve(String name)
    {
        try
        {
            Field field = RenderSystem.class.getDeclaredField(name);

            field.setAccessible(true);

            return field;
        }
        catch (ReflectiveOperationException e)
        {
            System.out.println("[BBS shaders] cannot reach RenderSystem." + name + "; BBS pipelines rely on the engine's own shader source");

            return null;
        }
    }
}
