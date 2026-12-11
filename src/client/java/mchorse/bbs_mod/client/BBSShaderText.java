package mchorse.bbs_mod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Expands {@code #include}/{@code #moj_import} in GLSL on the Java side so the engine's compiler never has
 * to call back into the mod.
 *
 * <p>The callback path is what killed the JVM: {@code GlslCompiler.processInclude} invokes
 * {@code BBSShaderSource.getInclude} through a foreign-function upcall, and three separate runs died with
 * {@code EXCEPTION_ACCESS_VIOLATION} while writing about 128 KB below the current stack pointer — i.e. the
 * upcall path ran off the committed stack while it was inside our code. Flattening removes the upcall
 * entirely: the compiler receives self-contained text and has nothing to ask us for.</p>
 *
 * <p>This is a text substitution, not a preprocessor: conditionals and macros are left untouched. The one
 * hard GLSL rule handled here is {@code #version} — it must be the first non-comment line and may appear
 * only once, so a version directive coming from an include is dropped and only the outer file keeps its
 * own.</p>
 */
public final class BBSShaderText
{
    /** {@code #include <ns:file.glsl>} / {@code #moj_import "ns:file.glsl"}, allowing leading indentation. */
    private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*#(?:include|moj_import)\\s*[<\"]([^>\"]+)[>\"]\\s*$");
    private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#version[^\\n]*\\n?");

    private static final int MAX_DEPTH = 12;

    private static int missing;

    private BBSShaderText()
    {}

    public static String flatten(String text)
    {
        if (text == null)
        {
            return null;
        }

        return expand(text, 0, new LinkedHashSet<>(), true);
    }

    private static String expand(String text, int depth, Set<String> visited, boolean root)
    {
        String body = root ? text : VERSION.matcher(text).replaceAll("");

        if (depth >= MAX_DEPTH)
        {
            return body + "\n// bbs: include depth limit reached\n";
        }

        Matcher matcher = INCLUDE.matcher(body);
        StringBuilder out = new StringBuilder(body.length() + 256);
        int last = 0;

        while (matcher.find())
        {
            out.append(body, last, matcher.start());

            String include = matcher.group(1).trim();

            out.append('\n').append(resolve(include, depth, visited)).append('\n');
            last = matcher.end();
        }

        out.append(body, last, body.length());

        return out.toString();
    }

    private static String resolve(String include, int depth, Set<String> visited)
    {
        String id = include.contains(":") ? include : "minecraft:" + include;

        if (!visited.add(id))
        {
            return "// bbs: include cycle at " + id;
        }

        String source = readInclude(id);

        if (source == null)
        {
            if (missing ++ < 8)
            {
                System.out.println("[BBS shaders] missing include " + id + " (left as a comment)");
            }

            visited.remove(id);

            return "// bbs: missing include " + id;
        }

        String expanded = expand(source, depth + 1, visited, false);

        visited.remove(id);

        return expanded;
    }

    /**
     * {@code ns:path} maps to {@code /assets/<ns>/shaders/include/<path>}; the class loader answers for both
     * the game jar and the mod jar, and the resource manager is the fallback for packs that override one.
     */
    private static String readInclude(String id)
    {
        String namespace = id.substring(0, id.indexOf(':'));
        String path = id.substring(id.indexOf(':') + 1);
        String resource = "/assets/" + namespace + "/shaders/include/" + path;
        String source = readClasspath(resource);

        if (source != null)
        {
            return source;
        }

        return readResourceManager(Identifier.fromNamespaceAndPath(namespace, "shaders/include/" + path));
    }

    private static String readClasspath(String path)
    {
        try (InputStream in = BBSShaderText.class.getResourceAsStream(path))
        {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            return null;
        }
    }

    private static String readResourceManager(Identifier file)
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
}
