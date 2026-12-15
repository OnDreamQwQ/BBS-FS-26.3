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
        /* BBS pipelines are compiled from OUR source and from nothing else: the engine has no copy of the
         * shader files (that is precisely why it used to fail), and asking it first would throw and be
         * caught once per drawn frame - a stack trace per frame on the render thread. Its failure is
         * therefore allowed to propagate for these, with our own message attached. */
        if (isBBS(pipeline))
        {
            try
            {
                CompiledRenderPipeline compiled = super.get(pipeline);

                if (compiled == null && failures ++ < 8)
                {
                    System.out.println("[BBS shaders] " + pipeline.getLocation() + " compiled to null (the device rejected it)");
                }

                if (routed.add(pipeline.getLocation().toString()))
                {
                    System.out.println("[BBS shaders] route=ours location=" + pipeline.getLocation());
                }

                return compiled;
            }
            catch (Throwable error)
            {
                /* A pipeline built lazily (BBSShader.pipeline) is not in vanilla's registry, and the plain cache
                 * resolves by LOCATION there: "Failed to find or load pipeline bbs:pipeline/bbs/...". Register
                 * it once and retry; the retry still compiles from BBSShaderSource, so the engine's own source
                 * is never asked for a bbs shader. */
                try
                {
                    if (routed.add("engine|" + pipeline.getLocation()))
                    {
                        System.out.println("[BBS shaders] route=engine location=" + pipeline.getLocation() + " (our cache missed, engine registry lookup failed)");
                    }

                    net.minecraft.client.renderer.RenderPipelines.register(pipeline);

                    CompiledRenderPipeline late = super.get(pipeline);

                    if (late != null)
                    {
                        if (lateRetries ++ < 8)
                        {
                            System.out.println("[BBS shaders] " + pipeline.getLocation() + " registered late and compiled");
                        }

                        return late;
                    }
                }
                catch (Throwable lateError)
                {
                    /* Fall through: the original error names the pipeline the caller asked for. */
                }

                if (failures ++ < 8)
                {
                    System.out.println("[BBS shaders] " + pipeline.getLocation() + " failed to compile: " + error);
                }

                throw error;
            }
        }

        /* Everything vanilla stays the engine's business. Do not swallow its error and retry against our
         * source: our source has no vanilla shaders, so the retry can only turn a clear "pipeline X failed"
         * into an obscure null-source error. */
        if (this.delegate != null)
        {
            return this.delegate.get(pipeline);
        }

        return super.get(pipeline);
    }

    /** Pipelines compiled by BBS itself with {@link BBSShaderSource} - BBS2 compiles and holds these too. */
    private static final java.util.Map<RenderPipeline, CompiledRenderPipeline> OWNED = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Set<String> OWNED_LOGGED = new java.util.HashSet<>();

    /**
     * Compile a pipeline with OUR shader source and keep the result, like BBS2's {@code SchichtShader}:
     * {@code device.compilePipeline(pipeline, source, Runnable::run).join().finishCompile()}. Drawing with the
     * returned object never asks the engine's location-keyed cache again - that cache is where
     * {@code Failed to find or load pipeline bbs:...} comes from.
     */
    public static CompiledRenderPipeline owned(RenderPipeline pipeline)
    {
        CompiledRenderPipeline compiled = OWNED.get(pipeline);

        if (compiled != null && !compiled.isClosed())
        {
            return compiled;
        }

        GpuDevice device = RenderSystem.getDevice();

        if (device == null)
        {
            /* No device yet (startup / shutdown): let the engine answer, it knows better than NPE here. */
            return RenderSystem.getCompiledPipeline(pipeline);
        }

        CompiledRenderPipeline result = device.compilePipeline(pipeline, BBSShaderSource.INSTANCE, Runnable::run).join().finishCompile();

        if (OWNED_LOGGED.add(pipeline.getLocation().toString()))
        {
            System.out.println("[BBS shaders] compiled " + pipeline.getLocation() + " (own source)");
        }

        OWNED.put(pipeline, result);

        return result;
    }

    /** BBS pipelines are compiled by us; vanilla pipelines stay with the engine. */
    public static CompiledRenderPipeline compiled(RenderPipeline pipeline)
    {
        return isBBS(pipeline) ? owned(pipeline) : RenderSystem.getCompiledPipeline(pipeline);
    }
    private static boolean isBBS(RenderPipeline pipeline)
    {
        return pipeline.getLocation().getNamespace().equals("bbs");
    }

    /**
     * Puts a wrapper in front of the engine's current and fallback pipeline caches. Idempotent: a wrapped
     * cache is left alone. Call it after every shader reload (we do it from the client tick).
     */
    private static int failures;

    /** Late registrations that needed a registry entry to resolve (diagnostic counter). */
    private static int lateRetries;

    /** Locations already reported, so the route log stays one line per pipeline. */
    private static final java.util.Set<String> routed = new java.util.HashSet<>();
    private static boolean reportedMissing;
    private static boolean reportedInstallFailure;

    public static void install()
    {
        /* Anything thrown out of here lands on the client tick and kills the game, and the only thing this
         * method does is an optimisation of where a pipeline gets compiled. It must never be fatal. */
        try
        {
            installOnce();
        }
        catch (Throwable t)
        {
            if (!reportedInstallFailure)
            {
                reportedInstallFailure = true;

                System.out.println("[BBS shaders] could not hook the engine pipeline cache (" + t + ") - compiling on our own");
            }
        }
    }

    private static void installOnce()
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
            /* Write the field, do not call setFallbackPipelineCache: that setter rejects a second call
             * ("Fallback pipeline cache already set") and the engine has already installed its own cache
             * during the shader reload - so the guarded setter can NEVER be used to wrap an existing one. */
            if (write(FALLBACK, "fallbackPipelineCache", new BBSPipelineCache(device, fallback)))
            {
                System.out.println("[BBS shaders] wrapped the fallback pipeline cache (" + fallback.getClass().getSimpleName() + ")");
            }
        }

        if (current != null && !(current instanceof BBSPipelineCache))
        {
            if (write(CURRENT, "currentPipelineCache", new BBSPipelineCache(device, current)))
            {
                System.out.println("[BBS shaders] wrapped the current pipeline cache (" + current.getClass().getSimpleName() + ")");
            }
        }
    }

    /** Writes a private static cache field. Returns false (with one line) when the field moved. */
    private static boolean write(Field field, String name, PipelineCache value)
    {
        Field target = field != null ? field : resolve(name);

        if (target == null)
        {
            System.out.println("[BBS shaders] cannot reach RenderSystem." + name + " - BBS compiles on its own");

            return false;
        }

        try
        {
            target.set(null, value);

            return true;
        }
        catch (ReflectiveOperationException e)
        {
            System.out.println("[BBS shaders] cannot write RenderSystem." + name + ": " + e);

            return false;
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
