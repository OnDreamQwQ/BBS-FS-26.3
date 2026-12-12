package mchorse.bbs_mod.client;

import org.lwjgl.nanovg.NanoVG;

/**
 * Diagnostic for the NanoVG dependency (film panels). Logs, once, whether the jar classes and the
 * platform natives are actually reachable from the running game — the reference's film editor
 * surfaces can only be ported if both are present, so this is the evidence for that decision.
 *
 * <p>It is a probe, not a feature: nothing is drawn and no state is kept.
 */
public final class NanoSmoke
{
    private static boolean gemeldet;

    private NanoSmoke()
    {}

    public static void pruefe()
    {
        if (gemeldet)
        {
            return;
        }

        gemeldet = true;

        try
        {
            Class.forName("org.lwjgl.nanovg.NanoVG");

            System.out.println("[BBS nano] jar=ok");
        }
        catch (Throwable t)
        {
            System.out.println("[BBS nano] jar=missing reason=" + t.getClass().getSimpleName());

            return;
        }

        /* No Library.loadNative in this LWJGL build: reach the natives through the first
         * NanoVGGL3 call instead. An UnsatisfiedLinkError here is the platform-without-natives
         * case, and its message names the library that failed. */

        try
        {
            long handle = org.lwjgl.nanovg.NanoVGGL3.nvgCreate(0);

            System.out.println("[BBS nano] natives=ok create=" + (handle == 0 ? "no-context" : "ok"));

            if (handle != 0)
            {
                org.lwjgl.nanovg.NanoVGGL3.nvgDelete(handle);
            }
        }
        catch (UnsatisfiedLinkError e)
        {
            System.out.println("[BBS nano] natives=missing platform="
                + System.getProperty("os.name") + "/" + System.getProperty("os.arch")
                + " reason=" + e.getMessage());
        }
        catch (Throwable t)
        {
            System.out.println("[BBS nano] create=unavailable reason=" + t.getClass().getSimpleName());
        }
    }
}
