/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.opengl.GlSampler;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.texture.TextureWrap;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class OpenGLTextures {
    private static boolean nichtGlGewarnt;

    /**
     * This class only speaks to the OpenGL backend. On Vulkan the GL ids and samplers simply do
     * not exist, so callers get a neutral value and the affected step is skipped — the texture is
     * still perfectly usable, it just cannot be inspected/configured through GL here.
     */
    private static void nichtGl(String schritt) {
        if (nichtGlGewarnt) {
            return;
        }
        nichtGlGewarnt = true;
        System.err.println("[BBS] " + schritt + " needs the OpenGL backend, skipping it");
    }

    public static int getId(GpuTexture texture) {
        if (texture instanceof GlTexture) {
            GlTexture glTexture = (GlTexture)texture;
            return glTexture.glId();
        }
        nichtGl("reading a texture id");
        return 0;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void generateMipmap(GpuTexture texture) {
        if (!(texture instanceof GlTexture)) {
            nichtGl("generating GPU mipmaps");
            return;
        }
        RenderSystem.assertOnRenderThread();
        int previous = GL11.glGetInteger((int)32873);
        try {
            GlStateManager._bindTexture((int)OpenGLTextures.getId(texture));
            int base = GL11.glGetTexParameteri((int)3553, (int)33084);
            int last = GL11.glGetTexParameteri((int)3553, (int)33085);
            try {
                GlStateManager._texParameter((int)3553, (int)33084, (int)0);
                GlStateManager._texParameter((int)3553, (int)33085, (int)(texture.getMipLevels() - 1));
                GL30.glGenerateMipmap((int)3553);
            }
            finally {
                GlStateManager._texParameter((int)3553, (int)33084, (int)base);
                GlStateManager._texParameter((int)3553, (int)33085, (int)last);
            }
        }
        finally {
            GlStateManager._bindTexture((int)previous);
        }
    }

    public static void configureSampler(GpuSampler sampler, TextureFilter filter, boolean mipmap, TextureWrap wrapS, TextureWrap wrapT) {
        if (!(sampler instanceof GlSampler)) {
            nichtGl("configuring a texture sampler");

            return;
        }
        GlSampler glSampler = (GlSampler)sampler;
        int minFilter = mipmap ? (filter.isLinear() ? 9985 : 9984) : filter.gl;
        GL33.glSamplerParameteri((int)glSampler.getId(), (int)10241, (int)minFilter);
        GL33.glSamplerParameteri((int)glSampler.getId(), (int)10242, (int)wrapS.gl);
        GL33.glSamplerParameteri((int)glSampler.getId(), (int)10243, (int)wrapT.gl);
    }

    public static ByteBuffer readRGBA(GpuTexture texture) {
        if (!(texture instanceof GlTexture)) {
            nichtGl("reading texture pixels back");

            return null;
        }
        RenderSystem.assertOnRenderThread();
        ByteBuffer pixels = MemoryUtil.memAlloc((int)Math.multiplyExact(Math.multiplyExact(texture.getWidth(0), texture.getHeight(0)), 4));
        int previous = GL11.glGetInteger((int)32873);
        int packBuffer = GL11.glGetInteger((int)35053);
        int alignment = GL11.glGetInteger((int)3333);
        int rowLength = GL11.glGetInteger((int)3330);
        int skipRows = GL11.glGetInteger((int)3331);
        int skipPixels = GL11.glGetInteger((int)3332);
        int imageHeight = GL11.glGetInteger((int)32876);
        int skipImages = GL11.glGetInteger((int)32875);
        try {
            GlStateManager._bindTexture((int)OpenGLTextures.getId(texture));
            GlStateManager._glBindBuffer((int)35051, (int)0);
            GlStateManager._pixelStore((int)3333, (int)1);
            GlStateManager._pixelStore((int)3330, (int)0);
            GlStateManager._pixelStore((int)3331, (int)0);
            GlStateManager._pixelStore((int)3332, (int)0);
            GlStateManager._pixelStore((int)32876, (int)0);
            GlStateManager._pixelStore((int)32875, (int)0);
            GL11.glGetTexImage((int)3553, (int)0, (int)6408, (int)5121, (ByteBuffer)pixels);
            ByteBuffer byteBuffer = pixels;
            return byteBuffer;
        }
        catch (Error | RuntimeException e) {
            MemoryUtil.memFree((ByteBuffer)pixels);
            throw e;
        }
        finally {
            GlStateManager._pixelStore((int)3333, (int)alignment);
            GlStateManager._pixelStore((int)3330, (int)rowLength);
            GlStateManager._pixelStore((int)3331, (int)skipRows);
            GlStateManager._pixelStore((int)3332, (int)skipPixels);
            GlStateManager._pixelStore((int)32876, (int)imageHeight);
            GlStateManager._pixelStore((int)32875, (int)skipImages);
            GlStateManager._glBindBuffer((int)35051, (int)packBuffer);
            GlStateManager._bindTexture((int)previous);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void readBGR(GpuTexture texture, int packBuffer, ByteBuffer pixels) {
        RenderSystem.assertOnRenderThread();
        int previousTexture = GL11.glGetInteger((int)32873);
        int previousBuffer = GL11.glGetInteger((int)35053);
        int alignment = GL11.glGetInteger((int)3333);
        int rowLength = GL11.glGetInteger((int)3330);
        int skipRows = GL11.glGetInteger((int)3331);
        int skipPixels = GL11.glGetInteger((int)3332);
        int imageHeight = GL11.glGetInteger((int)32876);
        int skipImages = GL11.glGetInteger((int)32875);
        try {
            GlStateManager._bindTexture((int)OpenGLTextures.getId(texture));
            GlStateManager._glBindBuffer((int)35051, (int)packBuffer);
            GlStateManager._pixelStore((int)3333, (int)1);
            GlStateManager._pixelStore((int)3330, (int)0);
            GlStateManager._pixelStore((int)3331, (int)0);
            GlStateManager._pixelStore((int)3332, (int)0);
            GlStateManager._pixelStore((int)32876, (int)0);
            GlStateManager._pixelStore((int)32875, (int)0);
            if (packBuffer == 0) {
                GL11.glGetTexImage((int)3553, (int)0, (int)32992, (int)5121, (ByteBuffer)pixels);
            } else {
                GL11.glGetTexImage((int)3553, (int)0, (int)32992, (int)5121, (long)0L);
            }
        }
        finally {
            GlStateManager._pixelStore((int)3333, (int)alignment);
            GlStateManager._pixelStore((int)3330, (int)rowLength);
            GlStateManager._pixelStore((int)3331, (int)skipRows);
            GlStateManager._pixelStore((int)3332, (int)skipPixels);
            GlStateManager._pixelStore((int)32876, (int)imageHeight);
            GlStateManager._pixelStore((int)32875, (int)skipImages);
            GlStateManager._glBindBuffer((int)35051, (int)previousBuffer);
            GlStateManager._bindTexture((int)previousTexture);
        }
    }

    public static void readDepth(GpuTexture texture, int x, int y, int width, int height, FloatBuffer pixels) {
        RenderSystem.assertOnRenderThread();
        if (!texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || width < 1 || height < 1 || x + width > texture.getWidth(0) || y + height > texture.getHeight(0) || pixels.remaining() < Math.multiplyExact(width, height)) {
            throw new IllegalArgumentException("Invalid depth readback region");
        }
        OpenGLTextures.readPixels(texture, x, y, width, height, true, 5126, MemoryUtil.memAddress((FloatBuffer)pixels));
    }

    public static void readColor(GpuTexture texture, int x, int y, int width, int height, FloatBuffer pixels) {
        RenderSystem.assertOnRenderThread();
        if (texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || width < 1 || height < 1 || x + width > texture.getWidth(0) || y + height > texture.getHeight(0) || pixels.remaining() < Math.multiplyExact(Math.multiplyExact(width, height), 4)) {
            throw new IllegalArgumentException("Invalid color readback region");
        }
        OpenGLTextures.readPixels(texture, x, y, width, height, false, 5126, MemoryUtil.memAddress((FloatBuffer)pixels));
    }

    public static int readColor(GpuTexture texture, int x, int y) {
        RenderSystem.assertOnRenderThread();
        if (texture.getFormat().hasDepthAspect() || x < 0 || y < 0 || x >= texture.getWidth(0) || y >= texture.getHeight(0)) {
            throw new IllegalArgumentException("Invalid color readback position");
        }
        try (MemoryStack stack = MemoryStack.stackPush();){
            ByteBuffer pixel = stack.malloc(4);
            OpenGLTextures.readPixels(texture, x, y, 1, 1, false, 5121, MemoryUtil.memAddress((ByteBuffer)pixel));
            int n = Byte.toUnsignedInt(pixel.get(3)) << 24 | Byte.toUnsignedInt(pixel.get(0)) << 16 | Byte.toUnsignedInt(pixel.get(1)) << 8 | Byte.toUnsignedInt(pixel.get(2));
            return n;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void readPixels(GpuTexture texture, int x, int y, int width, int height, boolean depth, int type, long address) {
        int previous = GL11.glGetInteger((int)36010);
        int packBuffer = GL11.glGetInteger((int)35053);
        int alignment = GL11.glGetInteger((int)3333);
        int rowLength = GL11.glGetInteger((int)3330);
        int skipRows = GL11.glGetInteger((int)3331);
        int skipPixels = GL11.glGetInteger((int)3332);
        int swapBytes = GL11.glGetInteger((int)3328);
        int framebuffer = GlStateManager.glGenFramebuffers();
        try {
            GlStateManager._glBindFramebuffer((int)36008, (int)framebuffer);
            GlStateManager._glFramebufferTexture2D((int)36008, (int)(depth ? 36096 : 36064), (int)3553, (int)OpenGLTextures.getId(texture), (int)0);
            GL11.glReadBuffer((int)(depth ? 0 : 36064));
            GlStateManager._glBindBuffer((int)35051, (int)0);
            GlStateManager._pixelStore((int)3333, (int)1);
            GlStateManager._pixelStore((int)3330, (int)0);
            GlStateManager._pixelStore((int)3331, (int)0);
            GlStateManager._pixelStore((int)3332, (int)0);
            GlStateManager._pixelStore((int)3328, (int)0);
            GL11.nglReadPixels((int)x, (int)y, (int)width, (int)height, (int)(depth ? 6402 : 6408), (int)type, (long)address);
        }
        finally {
            GlStateManager._pixelStore((int)3333, (int)alignment);
            GlStateManager._pixelStore((int)3330, (int)rowLength);
            GlStateManager._pixelStore((int)3331, (int)skipRows);
            GlStateManager._pixelStore((int)3332, (int)skipPixels);
            GlStateManager._pixelStore((int)3328, (int)swapBytes);
            GlStateManager._glBindBuffer((int)35051, (int)packBuffer);
            GlStateManager._glBindFramebuffer((int)36008, (int)previous);
            GlStateManager._glDeleteFramebuffers((int)framebuffer);
        }
    }
}

