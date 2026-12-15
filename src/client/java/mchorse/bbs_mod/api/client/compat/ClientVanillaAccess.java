package mchorse.bbs_mod.api.client.compat;

import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import mchorse.bbs_mod.graphics.Framebuffer;

/**
 * The client half of {@link mchorse.bbs_mod.api.compat.VanillaAccess}.
 *
 * <p>Swapping the game's framebuffer is how BBS renders a film at a size the window is not, and
 * an addon rendering into one of its own needs the same handle. Put back what you took: the game
 * draws into whatever is here when the frame ends.</p>
 */
public final class ClientVanillaAccess
{
    private ClientVanillaAccess()
    {}

    public static Framebuffer getFramebuffer(Minecraft client)
    {
        /* NOT EXPOSED BY 26.3: Minecraft no longer holds a Framebuffer field; the main target is now the
         * window surface (Minecraft.windowSurface()) and drawing goes through render passes. Nothing
         * calls this today, so fail loudly instead of handing back a target that no longer exists. */
        throw new UnsupportedOperationException("26.3 has no Minecraft.framebuffer - use windowSurface()/render targets");
    }

    public static void setFramebuffer(Minecraft client, Framebuffer framebuffer)
    {
        throw new UnsupportedOperationException("26.3 has no Minecraft.framebuffer - rendering targets are owned by render passes");
    }
}
