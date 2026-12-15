package mchorse.bbs_mod.forms;

import java.util.HashMap;
import java.util.Map;

/**
 * TEMP(debug): [BBS-ITEM] probes for the item path.
 *
 * <p>Only prints; nothing here changes behaviour. Each key prints at most
 * {@link #GRENZE} times so a HUD full of items cannot flood the log. Remove this class and
 * every {@code ItemProbe} call site once the item path is closed.</p>
 */
public final class ItemProbe
{
    private static final int GRENZE = 6;
    private static final Map<String, Integer> GESEHEN = new HashMap<>();

    private ItemProbe()
    {}

    /** True while {@code schluessel} has been printed fewer than {@link #GRENZE} times. */
    public static boolean einmal(String schluessel)
    {
        Integer zahl = GESEHEN.get(schluessel);

        if (zahl != null && zahl >= GRENZE)
        {
            return false;
        }

        GESEHEN.put(schluessel, zahl == null ? 1 : zahl + 1);

        return true;
    }

    public static void zeile(String text)
    {
        System.out.println("[BBS-ITEM] " + text);
    }
}
