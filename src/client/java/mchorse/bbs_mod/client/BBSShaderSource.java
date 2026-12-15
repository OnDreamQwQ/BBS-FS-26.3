package mchorse.bbs_mod.client;

import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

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

        return read("/assets/" + file.getNamespace() + "/" + file.getPath());
    }

    /**
     * Resolves {@code #include <namespace:file.glsl>} for our own shaders.
     *
     * <p>This used to return {@code null} on the belief that BBS shaders were self contained. They are not:
     * {@code model.vsh} includes {@code minecraft:light.glsl}, {@code fog.glsl},
     * {@code dynamictransforms.glsl} and {@code projection.glsl}, and without those the compiler reports
     * {@code '#include' : not found for header name} followed by {@code ProjMat : undeclared identifier} and
     * the whole pipeline compiles to null - every BBS RenderType then dies at its first draw.</p>
     *
     * <p>Vanilla includes live in the game jar, BBS ones in the mod jar; both are reachable through the
     * class loader, and the resource manager is the fallback for packs that ship their own copy.</p>
     */
    @Override
    public CachedIncludeSource getInclude(Identifier id)
    {
        Identifier file = Identifier.fromNamespaceAndPath(id.getNamespace(), "shaders/include/" + id.getPath());
        String source = read("/assets/" + file.getNamespace() + "/" + file.getPath());

        if (source == null)
        {
            source = readFromResourceManager(file);
        }

        if (source == null)
        {
            if (misses ++ < 8)
            {
                System.out.println("[BBS shaders] no such include: " + id);
            }

            return CachedIncludeSource.createError("bbs: cannot read include " + id);
        }

        return CachedIncludeSource.create(id, source);
    }

    private static String readFromResourceManager(Identifier file)
    {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft == null)
        {
            return null;
        }

        try
        {
            Optional<Resource> resource = minecraft.getResourceManager().getResource(file);

            if (resource.isEmpty())
            {
                return null;
            }

            try (InputStream in = resource.get().open())
            {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        catch (IOException | RuntimeException e)
        {
            return null;
        }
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
