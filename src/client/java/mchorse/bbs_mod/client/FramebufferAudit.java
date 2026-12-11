package mchorse.bbs_mod.client;

import org.lwjgl.opengl.GL30;

/**
 * Edge-triggered "somebody left a framebuffer bound" check.
 *
 * <p>{@code Framebuffer.bind()} is still real GL in 26.3, and every BBS offscreen pass (form panels,
 * model previews, film framebuffers) binds and must unbind. A single missed unbind bleeds into the next
 * frame and shows up as "the world went black" — a symptom that is easy to see and hard to attribute.
 * This prints the leaked name the first time it happens in an episode, then stays quiet until the binding
 * returns to the default so the log cannot flood.</p>
 */
public final class FramebufferAudit
{
    private static boolean reported;

    private FramebufferAudit()
    {}

    /** Called from END_CLIENT_TICK: between frames, the default framebuffer is the only correct binding. */
    public static void check()
    {
        int bound = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        if (bound != 0 && !reported)
        {
            reported = true;

            System.out.println("[BBS fb] LEFT BOUND: " + bound);
        }
        else if (bound == 0)
        {
            reported = false;
        }
    }
}
