package mchorse.bbs_mod.client;

import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reads BBS GLSL straight out of the mod jar.
 *
 * <p>26.3 compiles every registered {@code RenderPipeline} through the {@code ShaderSource} owned by the
 * engine's {@code GameRenderer}, and that one resolves shader ids in the reload's resource manager. For a
 * pipeline registered by a mod the lookup ends in {@code FileNotFoundException} even though the file is in
 * the jar, and the render thread dies with {@code Failed to find or load pipeline bbs:pipeline/...}.
 * Compiling from our own classpath sidesteps that resolution entirely.</p>
 */
public final class BBSShaderSource implements ShaderSource
{
    public static final BBSShaderSource INSTANCE = new BBSShaderSource();

    private static int misses;
    private static int reads;

    private BBSShaderSource()
    {
    }

    @Override
    public String getShader(Identifier id, ShaderType type)
    {
        Identifier file = type.idConverter().idToFile(id);

        /* Flattened here, on the Java side: the compiler must never call back into the mod through a
         * foreign-function upcall. That upcall path is what produced EXCEPTION_ACCESS_VIOLATION three runs
         * in a row while writing ~128 KB below the stack pointer. */
        return BBSShaderText.flatten(read("/assets/" + file.getNamespace() + "/" + file.getPath()));
    }

    /**
     * Includes are flattened before the compiler sees them, so this is not expected to be called at all.
     *
     * <p>It used to resolve the include itself and hand back {@code CachedIncludeSource}; that resolution
     * ran on the upcall path and is gone on purpose. If the engine does ask anyway, a compile error is the
     * correct answer: a shader that fails to build is recoverable, a JVM that faults is not.</p>
     */
    @Override
    public CachedIncludeSource getInclude(Identifier id)
    {
        return CachedIncludeSource.createError("bbs: includes are flattened (" + id + ")");
    }

    @Override
    public void close()
    {
    }

    private static String read(String path)
    {
        try (InputStream in = BBSShaderSource.class.getResourceAsStream(path))
        {
            if (in == null)
            {
                if (misses ++ < 8)
                {
                    System.out.println("[BBS shaders] no such shader resource: " + path);
                }

                return null; /* "missing" - exactly what the engine's own source reports */
            }

            if (reads ++ < 8)
            {
                System.out.println("[BBS shaders] read " + path);
            }

            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            return null;
        }
    }
}
