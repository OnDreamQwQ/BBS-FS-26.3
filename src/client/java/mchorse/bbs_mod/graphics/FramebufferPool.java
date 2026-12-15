package mchorse.bbs_mod.graphics;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import org.lwjgl.opengl.GL30;

/**
 * Recycles off-screen targets by size, ported from BBS 2.3.1. The budget is computed from the
 * attached textures and their format block size, so it works for any attachment set instead of
 * assuming one colour format.
 */
public class FramebufferPool
{
    private static final int MAX_IDLE_BUFFERS = 8;
    private static final long MAX_IDLE_BYTES = 0x8000000L;

    private final Set<Framebuffer> idle = new LinkedHashSet<>();
    private final Set<Framebuffer> active = new HashSet<>();
    private long idleBytes;

    private static long getBytes(Framebuffer framebuffer)
    {
        long bytes = 0L;

        for (Texture texture : framebuffer.textures)
        {
            bytes += (long) texture.width * (long) texture.height * (long) texture.getFormat().bytesProPixel();
        }

        return bytes;
    }

    protected Framebuffer create(int width, int height)
    {
        Framebuffer framebuffer = new Framebuffer().deleteTextures();

        try
        {
            /*
             * 26.3-Form: der Anhängepunkt ist explizit (kein attach(Texture) mehr, das ihn
             * errät), Filter und Wrap sind rohe GL-Konstanten ({@link TextureFilter#gl}), und
             * Tiefe liegt in einer eigenen Textur mit eigenem Format statt in einem
             * kombinierten DEPTH_STENCIL. Genau wie in {@link FormFramebuffer}.
             */
            Texture texture = new Texture();

            texture.setSize(width, height);
            texture.setFilter(TextureFilter.NEAREST.gl);
            texture.setWrap(TextureWrap.CLAMP_TO_EDGE.gl);
            framebuffer.attach(texture, GL30.GL_COLOR_ATTACHMENT0);

            Texture depth = new Texture();

            depth.setFormat(TextureFormat.DEPTH_F24);
            depth.setSize(width, height);
            framebuffer.attach(depth, TextureFormat.DEPTH_F24.attachment);


            return framebuffer;
        }
        catch (Error | RuntimeException e)
        {
            framebuffer.delete();

            throw e;
        }
    }

    public Framebuffer get(int width, int height)
    {
        Iterator<Framebuffer> iterator = this.idle.iterator();

        while (iterator.hasNext())
        {
            Framebuffer framebuffer = iterator.next();
            Texture texture = framebuffer.getMainTexture();

            if (texture.width != width || texture.height != height)
            {
                continue;
            }

            iterator.remove();
            this.idleBytes -= getBytes(framebuffer);
            this.active.add(framebuffer);

            return framebuffer;
        }

        Framebuffer framebuffer = this.create(width, height);

        this.active.add(framebuffer);

        return framebuffer;
    }

    public void release(Framebuffer framebuffer)
    {
        if (!this.active.remove(framebuffer))
        {
            return;
        }

        this.idle.add(framebuffer);
        this.idleBytes += getBytes(framebuffer);

        Iterator<Framebuffer> iterator = this.idle.iterator();

        while (this.idle.size() > MAX_IDLE_BUFFERS || this.idleBytes > MAX_IDLE_BYTES)
        {
            Framebuffer oldest = iterator.next();

            iterator.remove();
            this.idleBytes -= getBytes(oldest);
            oldest.delete();
        }
    }

    public void delete()
    {
        for (Framebuffer framebuffer : this.idle)
        {
            framebuffer.delete();
        }

        for (Framebuffer framebuffer : this.active)
        {
            framebuffer.delete();
        }

        this.idle.clear();
        this.active.clear();
        this.idleBytes = 0L;
    }
}
