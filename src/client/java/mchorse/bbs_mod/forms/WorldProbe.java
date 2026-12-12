package mchorse.bbs_mod.forms;

/**
 * TEMP(debug): [BBS-WORLD] probes for the world phase.
 *
 * <p>Only prints; the counts answer the two questions the log cannot: does a form draw reach the
 * world pass at all, and does the deferred queue ever drain. Each key prints at most
 * {@link #GRENZE} times. Remove this class and its call sites once the world path is closed.</p>
 */
public final class WorldProbe
{
    private static final int GRENZE = 8;
    private static final java.util.Map<String, Integer> GESEHEN = new java.util.HashMap<>();

    private WorldProbe()
    {}

    public static void zeile(String text)
    {
        int n = GESEHEN.merge(text, 1, Integer::sum);

        if (n <= GRENZE)
        {
            System.out.println("[BBS-WORLD] " + text);
        }
    }

    /** One world-phase model draw reaching the renderer. */
    public static void modell(int ecken)
    {
        zeile("submit verts=" + ecken);
    }

    private static int drains;

    /** Every sixtieth call: how many off-screen flushes were parked and are being replayed. */
    public static void drain(int parked)
    {
        if (++drains % 60 == 0)
        {
            System.out.println("[BBS-WORLD] drain parked=" + parked);
        }
    }
}
