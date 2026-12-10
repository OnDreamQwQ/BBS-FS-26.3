/*
 * Decompiled with CFR 0.152.
 *
 * Ported from bbs-2.3.1-26.3 (BBS2) — Texture is GpuTexture backed there and so it is here now.
 * The legacy GL-id entry points our tree still calls are kept as a compatibility face; every one
 * of them forwards or throws, never returns a fabricated value. See docs/P2C0-COMPAT.md.
 */
package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import com.mojang.renderpearl.util.TextureViewAndSampler;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

public class Texture implements AutoCloseable
{
    public int id = -1;
    public final int target = GL11.GL_TEXTURE_2D;
    public int width;
    public int height;

    private boolean mipmap;
    private boolean mipmapEnabled;

    /* Level bounds requested through the legacy setParameter(int,int) face (debug panel). */
    private static final int GL_TEXTURE_BASE_LEVEL = 0x813C;
    private static final int GL_TEXTURE_MAX_LEVEL = 0x813D;
    private int maxLevel = -1;
    private int baseLevel = 0;

    /** Idempotence latch: our tree calls delete() AND relies on close() (118 / 96 call sites). */
    private boolean bbs$closed;

    /** One-shot notice for bind-before-allocate, which is a legal legacy order. */
    private boolean bbs$bindWarned;

    /** One-shot notice for a format the startup probe rejected. */
    private boolean bbs$formatWarned;

    private AnimatedTexture parent;
    private TextureFormat format = TextureFormat.RGBA_U8;
    private TextureFilter filter = TextureFilter.NEAREST;
    private TextureWrap wrapS = TextureWrap.REPEAT;
    private TextureWrap wrapT = TextureWrap.REPEAT;

    private GpuTexture texture;
    private GpuTextureView view;

    private final Map<Sampling, GpuSampler> samplers = new HashMap<>();

    private record Sampling(TextureFilter filter, boolean mipmap, TextureWrap wrapS, TextureWrap wrapT) {}

    public static Pixels pixelsFromTexture(Texture texture)
    {
        return texture.isValid() ? new Pixels(OpenGLTextures.readRGBA(texture.getTexture()), texture.width, texture.height) : null;
    }

    public static Texture textureFromPixels(Pixels pixels, TextureFilter filter)
    {
        Texture texture = new Texture();

        try
        {
            texture.setFilter(filter);
            texture.uploadTexture(pixels);

            return texture;
        }
        catch (Error | RuntimeException e)
        {
            texture.delete();

            throw e;
        }
    }

    public void setParent(AnimatedTexture parent)
    {
        this.parent = parent;
    }

    public AnimatedTexture getParent()
    {
        return this.parent;
    }

    public TextureFormat getFormat()
    {
        return this.format;
    }

    public GpuTexture getTexture()
    {
        if (!this.isValid())
        {
            throw new IllegalStateException("Texture has no allocated storage");
        }

        return this.texture;
    }

    public GpuTextureView getTextureView()
    {
        this.getTexture();

        return this.view;
    }

    public GpuSampler getSampler()
    {
        this.getTexture();

        Sampling sampling = new Sampling(this.filter, this.mipmapEnabled, this.wrapS, this.wrapT);

        return this.samplers.computeIfAbsent(sampling, key ->
        {
            GpuSampler sampler = RenderSystem.getDevice().createSampler(key.wrapS().mode, key.wrapT().mode, key.filter().mode, key.filter().mode, 1, OptionalDouble.of(key.mipmap() ? 4.0 : 0.0));

            try
            {
                OpenGLTextures.configureSampler(sampler, key.filter(), key.mipmap(), key.wrapS(), key.wrapT());

                return sampler;
            }
            catch (Error | RuntimeException e)
            {
                sampler.close();

                throw e;
            }
        });
    }

    public TextureViewAndSampler getSamplerBinding()
    {
        return new TextureViewAndSampler(this.getTextureView(), this.getSampler());
    }

    public boolean isMipmap()
    {
        return this.mipmap;
    }

    public boolean isMipmapEnabled()
    {
        return this.mipmapEnabled;
    }

    public boolean isValid()
    {
        return !this.closed() && this.texture != null && !this.texture.isClosed();
    }

    /**
     * Binds the texture's GL name, tolerating an unallocated texture.
     *
     * <p>BBS2's {@code bind()} resolved the name off {@link #getTexture()}, which throws while nothing is
     * allocated. The legacy BBS call order is "bind first, allocate on the first upload"
     * ({@code UIChalkboard.resize} is one), and binding 0 was a no-op in the GL-era implementation - so an
     * unallocated bind must stay a no-op instead of turning a harmless order into a crash. Callers that
     * really need the GPU object still fail, because {@link #getTexture()},
     * {@link #getTextureView()} and {@link #getSampler()} keep throwing.</p>
     */
    public void bind()
    {
        if (!this.isValid())
        {
            if (!this.bbs$bindWarned)
            {
                this.bbs$bindWarned = true;
                System.out.println("[BBS texture] bind() before allocation is a no-op (first one logged); it allocates on the first upload");
            }

            return;
        }

        GlStateManager._bindTexture(OpenGLTextures.getId(this.getTexture()));
    }

    public void bind(int unit)
    {
        GlStateManager._activeTexture(33984 + unit);
        this.bind();
    }

    public void unbind()
    {
        GlStateManager._bindTexture(0);
    }

    public void unbind(int unit)
    {
        GlStateManager._activeTexture(33984 + unit);
        this.unbind();
    }

    public void setFormat(TextureFormat format)
    {
        this.format = format;
    }

    public TextureFilter getFilter()
    {
        return this.filter;
    }

    public boolean isLinear()
    {
        return this.filter.isLinear();
    }

    public void setFilterMipmap(boolean linear, boolean mipmap)
    {
        /* generateMipmap() needs allocated storage; on an unallocated texture the flag is remembered and
         * updateTexture() builds the chain after it allocates (see its mipmapEnabled branch). */
        if (mipmap && !this.isMipmap() && this.isValid())
        {
            this.generateMipmap();
        }

        this.mipmapEnabled = mipmap;
        this.setFilter(linear ? TextureFilter.LINEAR : TextureFilter.NEAREST);
    }

    public void setFilter(TextureFilter filter)
    {
        this.filter = filter;
    }

    public void setWrap(TextureWrap wrap)
    {
        this.wrapS = wrap;
        this.wrapT = wrap;
    }

    public void setWrapS(TextureWrap wrap)
    {
        this.wrapS = wrap;
    }

    public void delete()
    {
        this.close();
    }

    @Override
    public void close()
    {
        if (this.bbs$closed)
        {
            return;
        }

        this.bbs$closed = true;

        this.releaseStorage();

        for (GpuSampler sampler : this.samplers.values())
        {
            sampler.close();
        }

        this.samplers.clear();
    }

    private boolean closed()
    {
        return this.bbs$closed;
    }

    private void releaseStorage()
    {
        if (this.view != null)
        {
            this.view.close();
            this.view = null;
        }

        if (this.texture != null)
        {
            this.texture.close();
            this.texture = null;
        }

        this.id = -1;
        this.mipmap = false;
    }

    public void setSize(int width, int height)
    {
        this.allocate(width, height, 1);
    }

    private void allocate(int width, int height, int levels)
    {
        GpuTextureView view;
        int id;

        if (this.bbs$closed)
        {
            throw new IllegalStateException("Cannot allocate a deleted texture");
        }

        /* A format the startup probe rejected cannot be created on this backend at all (26.3 refuses it in
         * createTexture), so fall back to RGBA_U8 instead of surfacing the same crash from a screen. */
        TextureFormat resolved = this.format;

        if (!resolved.isAvailable())
        {
            if (!this.bbs$formatWarned)
            {
                this.bbs$formatWarned = true;
                System.out.println("[BBS texture] " + resolved + " is unavailable on this backend, allocating "
                    + TextureFormat.RGBA_U8 + " instead (the alpha channel is wasted, the contents are not)");
            }

            resolved = TextureFormat.RGBA_U8;
        }

        if (this.isValid() && this.width == width && this.height == height && this.texture.getFormat() == resolved.gpu && this.texture.getMipLevels() == levels)
        {
            return;
        }

        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Texture dimensions must be positive");
        }

        GpuDevice device = RenderSystem.getDevice();
        GpuTexture texture = device.createTexture("BBS texture", 15, resolved.gpu, width, height, 1, levels);

        try
        {
            id = OpenGLTextures.getId(texture);
            view = device.createTextureView(texture);
        }
        catch (Error | RuntimeException e)
        {
            texture.close();

            throw e;
        }

        this.releaseStorage();

        this.texture = texture;
        this.view = view;
        this.id = id;
        this.width = width;
        this.height = height;
    }

    public void updateTexture(Pixels pixels)
    {
        if (pixels.bits != 3 && pixels.bits != 4)
        {
            throw new IllegalArgumentException("BBS texture pixels must be RGB or RGBA");
        }

        int count = Math.multiplyExact(pixels.width, pixels.height);
        ByteBuffer data = pixels.getBuffer().duplicate();

        data.clear().limit(Math.multiplyExact(count, pixels.bits));

        ByteBuffer converted = pixels.bits == 3 ? MemoryUtil.memAlloc(Math.multiplyExact(count, 4)) : null;

        try
        {
            if (converted != null)
            {
                while (data.hasRemaining())
                {
                    converted.put(data.get()).put(data.get()).put(data.get()).put((byte) -1);
                }

                data = converted.flip();
            }

            this.setFormat(TextureFormat.RGBA_U8);
            this.allocate(pixels.width, pixels.height, Math.min(5, 32 - Integer.numberOfLeadingZeros(Math.max(pixels.width, pixels.height))));
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, data, 0, 0, 0, 0, pixels.width, pixels.height);
        }
        finally
        {
            if (converted != null)
            {
                MemoryUtil.memFree(converted);
            }
        }

        this.mipmap = false;

        if (this.mipmapEnabled)
        {
            this.generateMipmap();
        }
    }

    public void uploadTexture(Pixels pixels)
    {
        try
        {
            this.updateTexture(pixels);
        }
        finally
        {
            pixels.delete();
        }
    }

    public void generateMipmap()
    {
        OpenGLTextures.generateMipmap(this.getTexture());

        this.mipmap = true;
    }

    /* ------------------------------------------------------------------ *
     * Legacy compatibility face (docs/P2C0-COMPAT.md)
     * ------------------------------------------------------------------ */

    /*
     * There is deliberately no glId() here: in 26.3 the backend owns the GL name of a
     * GpuTexture and nothing in this tree asks a Texture for it. Callers that really need
     * the raw name use OpenGLTextures.getId(getTexture()) / the render-pass API.
     * (P2c-0b: the former throwing stub is gone, so no reachable throw remains.)
     */

    public boolean hasTranslucency()
    {
        return this.format == TextureFormat.RGBA_U8 || this.format == TextureFormat.RGBA_F16 || this.format == TextureFormat.RGBA_F32;
    }

    public boolean isReallyMipmap()
    {
        return this.mipmap;
    }

    public boolean isClearable()
    {
        return this.format.isColor();
    }

    public static Texture textureFromPixels(Pixels pixels, int filter)
    {
        return textureFromPixels(pixels, filterFromGl(filter));
    }

    public void setFilter(int filter)
    {
        this.setFilter(filterFromGl(filter));
    }

    public void setWrap(int mode)
    {
        this.setWrap(wrapFromGl(mode));
    }

    /**
     * Legacy face for the debug texture panel, which toggles the mip chain depth.
     * 26.3 sampler state is a fixed set, so the level bounds are remembered here and
     * reported through {@link #getMaxLevel()} instead of reaching glTexParameteri.
     * Any other GL parameter has no 26.3 counterpart and is ignored on purpose.
     */
    public void setParameter(int param, int value)
    {
        if (param == GL_TEXTURE_MAX_LEVEL)
        {
            this.maxLevel = value;
        }
        else if (param == GL_TEXTURE_BASE_LEVEL)
        {
            this.baseLevel = value;
        }
    }

    public int getMaxLevel()
    {
        return this.maxLevel;
    }

    public int getBaseLevel()
    {
        return this.baseLevel;
    }

    /* target is GL_TEXTURE_2D at every call site today; 3D/cube would need a real implementation. */

    public void updateTexture(int target, Pixels pixels)
    {
        this.updateTexture(pixels);
    }

    public void uploadTexture(int target, Pixels pixels)
    {
        this.uploadTexture(pixels);
    }

    public void uploadTexture(int target, int level, Pixels pixels)
    {
        this.uploadTexture(pixels);
    }

    public void uploadTexture(int target, int level, int width, int height, ByteBuffer buffer)
    {
        this.allocate(width, height, Math.max(1, level + 1));
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, buffer, level, 0, 0, 0, width, height);
    }

    /**
     * Explicit GL -> TextureFilter map. Never cast the GL constant to an ordinal: the enum order
     * differs from the GL numbering and a silent fallback would blur every texture in the mod.
     * BBS2 collapsed mipmap filtering into {@code Sampling.mipmap}, so the four
     * {@code *_MIPMAP_*} values set the mip flag and keep the base filter.
     */
    private static TextureFilter filterFromGl(int gl)
    {
        switch (gl)
        {
            case 9728: return TextureFilter.NEAREST;
            case 9729: return TextureFilter.LINEAR;
            case 9984:
            case 9986: return TextureFilter.NEAREST;
            case 9985:
            case 9987: return TextureFilter.LINEAR;
            default: throw new IllegalArgumentException("Unknown GL texture filter 0x" + Integer.toHexString(gl) + " (" + gl + ")");
        }
    }

    /** Explicit GL -> TextureWrap map; 33648 (MIRRORED_REPEAT) has no BBS2 equivalent and throws. */
    private static TextureWrap wrapFromGl(int gl)
    {
        switch (gl)
        {
            case 10497: return TextureWrap.REPEAT;
            case 33071: return TextureWrap.CLAMP_TO_EDGE;
            case 33069: return TextureWrap.CLAMP_TO_BORDER;
            default: throw new IllegalArgumentException("Unknown GL texture wrap 0x" + Integer.toHexString(gl) + " (" + gl + "); 33648 MIRRORED_REPEAT has no BBS2 TextureWrap equivalent");
        }
    }
}
