package mchorse.bbs_mod.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Bakes every glyph the mod's own translations need BEFORE the first GUI frame that shows them.
 *
 * <p>26.3 uploads a glyph's atlas page the moment the glyph is used ({@code FontTexture.add} ->
 * {@code CommandEncoder.writeToTexture}), and the command encoder refuses that while a render pass is
 * open: "Close the existing render pass before performing additional commands". The GUI pass is
 * always open while a screen draws text, so the first Chinese label of a screen that was never shown
 * before takes the whole client down - which is exactly how the form palette died on 26.3.</p>
 *
 * <p>Prewarming from a client tick runs with no pass open, so every later draw finds the glyph already
 * baked and only samples the atlas. The characters are read out of the mod's own {@code zh_cn.json},
 * i.e. the exact set the UI can display.</p>
 */
public final class FontPrewarm
{
    private static final Identifier ZH_CN = Identifier.fromNamespaceAndPath("bbs", "lang/zh_cn.json");

    private static boolean done;

    public static void prewarmIfNeeded()
    {
        if (done)
        {
            return;
        }

        Minecraft mc = Minecraft.getInstance();

        if (mc == null || mc.font == null || mc.getResourceManager() == null)
        {
            return;
        }

        done = true;

        try
        {
            Optional<Resource> resource = mc.getResourceManager().getResource(ZH_CN);

            if (resource.isEmpty())
            {
                return;
            }

            JsonElement root;

            try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8))
            {
                root = JsonParser.parseReader(reader);
            }

            if (!root.isJsonObject())
            {
                return;
            }

            Set<Integer> codePoints = new LinkedHashSet<>();

            collect(root.getAsJsonObject(), codePoints);

            for (int codePoint : codePoints)
            {
                /* width() resolves the glyph through FontSet, which bakes and uploads it now, while no
                 * pass is open. The result is discarded; only the side effect matters. */
                mc.font.width(new String(Character.toChars(codePoint)));
            }
        }
        catch (Throwable t)
        {
            org.slf4j.LoggerFactory.getLogger("BBS/font").warn(
                "[font] prewarming the translation glyphs failed; the first Chinese label may still crash", t);
        }
    }

    private static void collect(JsonObject object, Set<Integer> codePoints)
    {
        for (String key : object.keySet())
        {
            JsonElement value = object.get(key);

            if (value.isJsonObject())
            {
                collect(value.getAsJsonObject(), codePoints);
            }
            else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString())
            {
                String text = value.getAsString();

                text.codePoints().forEach(codePoints::add);
            }
        }
    }
}
