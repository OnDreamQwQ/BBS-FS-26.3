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

    private static final java.util.Map<String, Integer> AUSGEFUEHRT = new java.util.HashMap<>();

    /**
     * One draw actually entering the pass (the "exec" side of {@link #modell(int)}). Prints the
     * pose translation, the player position and whether the target is the main framebuffer, which
     * separates "never executed" from "executed with a wrong matrix" from "executed into the wrong
     * target". Bounded to the first 12 draws.
     */
    public static void ausfuehren(int ecken, float x, float y, float z, boolean main, String tag)
    {
        int n = AUSGEFUEHRT.merge(tag, 1, Integer::sum);

        if (n > 8)
        {
            return;
        }

        String cam = "?";

        try
        {
            net.minecraft.world.entity.player.Player spieler =
                net.minecraft.client.Minecraft.getInstance().player;

            if (spieler != null)
            {
                cam = String.format(java.util.Locale.ROOT, "%.2f,%.2f,%.2f",
                    spieler.getX(), spieler.getY(), spieler.getZ());
            }
        }
        catch (Throwable fehler)
        {
            cam = "err:" + fehler.getClass().getSimpleName();
        }

        System.out.println(String.format(java.util.Locale.ROOT,
            "[BBS-WORLD] exec verts=%d pose=%.2f,%.2f,%.2f cam=%s main=%s tag=%s",
            ecken, x, y, z, cam, main, tag));
    }
}
