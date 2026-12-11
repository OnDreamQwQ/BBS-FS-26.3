package mchorse.bbs_mod.graphics.texture;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.opengl.FrameBufferCache;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import com.mojang.renderpearl.backend.opengl.GlTextureView;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.BBSMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

import java.util.WeakHashMap;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
/**
 * Bridges a BBS raw-GL {@link Texture} (its {@code int} GL texture id) into the vanilla two-phase GUI
 * (1.21.6+) so {@link net.minecraft.client.gui.GuiGraphicsExtractor#drawTexture} can sample it.
 *
 * <p>Zero-copy: the existing GL id is ADOPTED by subclassing {@link GlTexture}/{@link GlTextureView}
 * (their constructors are {@code protected}, so reachable from subclasses without reflection) and
 * pointing the {@code glId} field at the BBS texture. Because we wrap the live GL object, dynamic BBS
 * textures (re-uploaded into the same id, e.g. animated frames or framebuffer previews) are reflected
 * automatically — no per-frame copy.</p>
 *
 * <p>BBS owns the GL id lifecycle ({@link Texture#delete()}); this wrapper therefore must NEVER delete
 * it, so {@link #close()} and the adopted {@link GlTexture#close()} are no-ops.</p>
 *
 * <p>Each adopted texture is registered once in the vanilla {@link net.minecraft.client.renderer.texture.TextureManager}
 * under a unique {@link Identifier}; the mapping is cached weakly by BBS {@link Texture} identity.</p>
 *
 * TODO(1.21.11 render): registered wrappers are never removed from the vanilla TextureManager (small,
 * bounded leak across the bounded BBS texture set). Add explicit deregistration if texture churn grows.
 */
public final class AdoptedTexture extends AbstractTexture
{
    /* Usage flags: exactly what the reference build uses (it passes the literal 12, i.e. binding |
     * render attachment). Sampling alone would need only the binding bit, but the reference admits
     * adopted textures as FBO attachments (colour-overlay swatches), so keep parity. */
    private static final int USAGE = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;

    /* 26.3: GlTexture/GlTextureView take the device's FrameBufferCache. Adopted textures are never
     * used as FBO attachments, so one private cache is enough; it only logs bookkeeping that never
     * happens. If one ever needs to be a render attachment, take the cache off the GpuDevice instead. */
    private static final FrameBufferCache FBO_CACHE = new FrameBufferCache();

    private static final Map<Texture, Identifier> REGISTRY = new WeakHashMap<>();

    /* Raw-GL-id cache (e.g. framebuffer-preview color textures handed to the int / Supplier overloads).
     * Keyed by glId rather than identity: ids are reused/bounded, so a plain map is fine. Unlike the
     * Texture-keyed cache this cannot be weak (the key is a primitive box), so this map retains its
     * wrappers — see the bounded-leak TODO in the class javadoc. */
    private static final Map<Integer, Identifier> GLID_REGISTRY = new WeakHashMap<>();

    /** Filter each adopted Texture was last registered with, so a change forces a re-adopt. */
    private static final Map<Texture, Boolean> LINEAR = new WeakHashMap<>();

    /** GL id + filter + size each adopted Texture was last registered with (see identifier(Texture)). */
    private static final Map<Texture, Long> STAMP = new WeakHashMap<>();

    /** Budget for the adoption diagnostic. */
    private static int ADOPT_LOG;

    /** Size+filter each adopted GL id was last registered with (ids get recycled by the driver). */
    private static final Map<Integer, Long> GLID_STAMP = new WeakHashMap<>();
    private static int counter;

    /** Budget for the "invalid texture" diagnostic - see identifier(Texture). */
    private static int ADOPT_DEBUG;

    /**
     * Return (registering on first use) the vanilla {@link Identifier} that resolves to a wrapper of
     * the given BBS texture. Returns {@code null} if the texture is not valid yet.
     */
    public static Identifier identifier(Texture texture)
    {
        if (texture == null || !texture.isValid())
        {
            /* Not a warning on its own: callers legitimately probe textures that are still being
             * uploaded, and the film preview asks every frame. Print a handful of times, otherwise a
             * single missing texture would bury the log. */
            if (ADOPT_DEBUG < 8)
            {
                ADOPT_DEBUG++;

                System.out.println("[BBS-ADOPT] invalid texture " + (texture == null ? "null" : ("id=" + texture.id + " " + texture.width + "x" + texture.height)));
            }

            return null;
        }

        Identifier id = REGISTRY.get(texture);
        boolean linear = texture.isLinear();
        /* GL id + size + filter: everything the cached wrapper bakes in. Allocate() reallocates and
         * frees the old GL name, so the stamp is what keeps a dead id out of the sampler. */
        long stamp = ((long) texture.id & 0xFFFFFFFFL) | (linear ? 1L << 32 : 0L) | ((long) texture.width << 33) | ((long) texture.height << 49);

        /* The sampler is baked into the wrapper at adoption time, so a cached entry keeps whatever filter
         * the texture had the FIRST time it was drawn. Textures change theirs afterwards (a billboard's
         * linear/mipmap flags, an editor toggling one), and the stale wrapper then sampled a pixel-art
         * texture blurred — permanently, since nothing ever re-registered it. Re-adopt when it changes. */
        /* Re-adopt when anything the wrapper baked in changed: the GL id (allocate() reallocates and the
         * driver frees the old name - the stale wrapper then samples a dead texture, which reads as black on
         * every surface that shows it), the filter, or the dimensions. */
        if (id != null && !Long.valueOf(stamp).equals(STAMP.get(texture)))
        {
            id = null;
        }

        if (id == null)
        {
            id = REGISTRY.get(texture);

            if (id == null)
            {
                id = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "adopted/" + (counter++));
                REGISTRY.put(texture, id);
            }

            Minecraft.getInstance().getTextureManager().register(id,
                new AdoptedTexture(texture.id, "bbs_adopted_" + texture.id,
                    texture.width, texture.height, linear));
            LINEAR.put(texture, linear);
            STAMP.put(texture, stamp);

            if (ADOPT_LOG < 8)
            {
                ADOPT_LOG++;

                System.out.println("[BBS tex] adopt id=" + id + " glId=" + texture.id + " size=" + texture.width + "x" + texture.height
                    + " fmt=" + texture.getFormat() + " linear=" + linear + " view=" + (texture.getTextureView() != null ? "yes" : "no"));
            }
        }

        return id;
    }

    /**
     * By-GL-id variant of {@link #identifier(Texture)}: adopt (zero-copy) an existing raw GL texture id
     * directly. Used by the {@code texturedBox(int,...)} / {@code texturedBox(Supplier,...)} bridges,
     * whose callers hand us a framebuffer-preview color texture as a bare {@code glId}.
     *
     * <p>{@code linear} selects the sampler filter (NEAREST for pixel UI, LINEAR for FBO previews).</p>
     *
     * TODO(1.21.11 render): verify at runtime. Caches by glId; the same id is assumed to keep its
     * dimensions/filter intent across frames (FBO previews resize by reallocating the same id, so the
     * cached wrapper's static width/height may go stale — re-register if preview resizing misbehaves).
     */
    public static Identifier identifier(int glId, int width, int height, boolean linear)
    {
        if (glId < 0)
        {
            return null;
        }

        Identifier id = GLID_REGISTRY.get(glId);
        long stamp = (linear ? 1L : 0L) | ((long) width << 1) | ((long) height << 33);

        /* Keyed by a bare GL id, which the driver RECYCLES: once an id is freed, the next texture to take
         * it inherited this cached wrapper — its size and, worse, its filter. That is how unrelated
         * textures started sampling linear and never went back. Re-adopt whenever the id is presented with
         * a different size or filter. */
        if (id != null && !Long.valueOf(stamp).equals(GLID_STAMP.get(glId)))
        {
            id = null;
        }

        if (id == null)
        {
            id = GLID_REGISTRY.get(glId);

            if (id == null)
            {
                id = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "adopted/glid_" + glId);
                GLID_REGISTRY.put(glId, id);
            }

            Minecraft.getInstance().getTextureManager().register(id,
                new AdoptedTexture(glId, "bbs_adopted_glid_" + glId, width, height, linear));
            GLID_STAMP.put(glId, stamp);
        }

        return id;
    }

    /**
     * Adopt {@code texture} under an id the CALLER chose, rather than one made up here. For a
     * texture a render layer has to NAME before it exists — the colour overlay's swatch, which a
     * layer is built around long before any colour is put into it. Re-registering is how a changed
     * GL id (a re-made texture) reaches the layers that name it.
     */
    public static void register(Identifier id, Texture texture)
    {
        Minecraft.getInstance().getTextureManager().register(id,
            new AdoptedTexture(texture.id, "bbs_adopted_" + texture.id, texture.width, texture.height, texture.isLinear()));
    }

    /**
     * Adopt a raw GL id as a vanilla GPU texture, registering nothing: for handing a BBS texture to
     * an API that speaks {@link GpuTexture} rather than drawing it (Iris' PBR maps, which it reads
     * the GL name back out of). BBS still owns the id — the wrapper never frees it.
     */
    public static GpuTexture adopt(int glId, String label, int width, int height)
    {
        return new AdoptedGlTexture(glId, label, width, height);
    }

    /**
     * Shared constructor for both entry points: adopt the existing GL id {@code glId} (zero-copy) into
     * a vanilla {@link GlTexture}/{@link GlTextureView} pair with a clamping sampler.
     */
    private AdoptedTexture(int glId, String label, int width, int height, boolean linear)
    {
        AdoptedGlTexture glTexture = new AdoptedGlTexture(glId, label, width, height);

        /* 26.3: AbstractTexture exposes the pair as `texture` / `textureView` (GpuTexture and
         * GpuTextureView). Without these two lines the registered wrapper has a null view and every
         * GUI sample of an adopted BBS texture draws nothing (or NPEs in the sampler). */
        this.texture = glTexture;
        this.textureView = new AdoptedGlTextureView(glTexture);

        FilterMode filter = linear ? FilterMode.LINEAR : FilterMode.NEAREST;

        this.sampler = RenderSystem.getSamplerCache().getSampler(
            AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, filter, filter, false);
    }

    @Override
    public void close()
    {
        /* BBS owns the underlying GL id; never delete it here. */
    }

    /** {@link GlTexture} that adopts an existing GL id instead of allocating a new GL texture. */
    private static final class AdoptedGlTexture extends GlTexture
    {
        private AdoptedGlTexture(int glId, String label, int width, int height)
        {
            /* 26.3 ctor (verified against the 3.0-beta-10-26.3 reference build, which is the only
             * known-good 26.3 BBS: it passes usage first and the adopted GL id 8th):
             *   (int usage, String label, GpuFormat, int w, int h, int depth, int mips,
             *    int glId, FrameBufferCache)
             *
             * This port had the two ints SWAPPED - the adopted id was handed to `usage` and the
             * constant 12 to `glId`, so every adopted BBS texture sampled GL texture #12, i.e.
             * whatever the driver happened to have there. That is the "icons are noise / black"
             * symptom: the wrapper was valid, the registration was valid, the sampled id was not.
             */
            super(USAGE, label, GpuFormat.RGBA8_UNORM,
                Math.max(1, width), Math.max(1, height), 1, 1, glId, FBO_CACHE);
        }

        @Override
        public void close()
        {
            /* BBS owns the GL id; do not free it. */
        }
    }

    /** View over an {@link AdoptedGlTexture} (single mip level). */
    private static final class AdoptedGlTextureView extends GlTextureView
    {
        private AdoptedGlTextureView(AdoptedGlTexture texture)
        {
            super(texture, 0, 1, FBO_CACHE);
        }

        @Override
        public void close()
        {
            /* Underlying texture not owned; nothing to release. */
        }
    }
}
