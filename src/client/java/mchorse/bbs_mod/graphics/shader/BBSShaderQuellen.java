package mchorse.bbs_mod.graphics.shader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the GLSL side of a {@link BBSShader} uniform block and turns it into the same
 * "type name" list the Java side can build from {@code BBSUniform[]}, so the two can be
 * compared without a GL context (see {@link BBSShader#pruefeInclude()}).
 *
 * <p>Deliberately a tiny parser instead of a GLSL front end: the block only ever contains
 * scalar/vector/matrix declarations, and a lenient one would hide the drift this exists to
 * catch.</p>
 */
public final class BBSShaderQuellen
{
    private BBSShaderQuellen()
    {}

    /**
     * Reads one resource from the mod jar / dev classpath. Returns {@code null} when the file is
     * absent, which the caller reports with the shader name that needed it.
     */
    public static String leseInclude(String pfad)
    {
        try (InputStream stream = BBSShaderQuellen.class.getClassLoader().getResourceAsStream(pfad))
        {
            if (stream == null)
            {
                return null;
            }

            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            return null;
        }
    }

    /**
     * Extracts the members of {@code layout(std140) uniform BBSShaderUniforms { ... };} as
     * {@code "type name"} entries, in declaration order.
     */
    public static List<String> blockMitglieder(String text)
    {
        List<String> ergebnis = new ArrayList<>();
        String quelle = entferneKommentare(text);
        int block = quelle.indexOf(BBSShader.UNIFORM_BLOCK);

        if (block < 0)
        {
            return ergebnis;
        }

        int start = quelle.indexOf('{', block);
        int ende = start < 0 ? -1 : quelle.indexOf('}', start);

        if (start < 0 || ende < 0)
        {
            return ergebnis;
        }

        for (String deklaration : quelle.substring(start + 1, ende).split(";"))
        {
            String[] teile = deklaration.trim().split("\\s+");

            if (teile.length == 2 && !teile[0].isEmpty())
            {
                ergebnis.add(teile[0] + " " + teile[1]);
            }
            else if (!deklaration.isBlank())
            {
                /* A member this parser does not understand must not be skipped silently. */
                ergebnis.add("? " + deklaration.trim().replaceAll("\\s+", " "));
            }
        }

        return ergebnis;
    }

    /** The GLSL type a {@link BBSUniform.Type} has to be declared as. */
    public static String glslTyp(BBSUniform.Type typ)
    {
        return switch (typ)
        {
            case INT -> "int";
            case FLOAT -> "float";
            case VEC2 -> "vec2";
            case VEC3 -> "vec3";
            case VEC4 -> "vec4";
            case MAT3 -> "mat3";
            case MAT4 -> "mat4";
        };
    }

    private static String entferneKommentare(String text)
    {
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }
}
