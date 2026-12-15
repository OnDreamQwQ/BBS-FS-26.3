package mchorse.bbs_mod.ui.utils;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import net.minecraft.client.renderer.rendertype.RenderType;
import java.util.HashMap;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.render.picker.BBSPickerRenderer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.PixelPackState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.Pair;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.WeakHashMap;
import java.util.Map;

/**
 * The off-screen colour target the picker shaders render the per-form/per-bone index colours into, plus the
 * {@code glReadPixels} read-back that turns the pixel under the cursor into a {@link Pair Pair&lt;Form, bone&gt;}.
 *
 * <p>1.21.11 port: the 1.21.1 code bound this raw-GL framebuffer with {@code glBindFramebuffer} and let an
 * immediate {@code RenderType.draw} land in it. In 1.21.5+ the immediate path renders into the GPU render
 * target (a {@link GpuTextureView}), not whatever FBO is bound by hand, so the picker draws are now driven by
 * {@link BBSPickerRenderer} through an explicit {@code CommandEncoder.createRenderPass} whose colour/depth come
 * from a device-owned colour ({@link #colorTexture}) + depth ({@link #depthTexture}) pair built here — the same
 * mechanism the removed preview capture used for the in-panel model preview. For read-back the colour texture's
 * GL id is attached to a private raw-GL framebuffer and {@code glReadPixels} samples the pixel under the cursor
 * (faithful to the original). The legacy raw-GL {@link Framebuffer} is retained only so {@code getMainTexture}
 * keeps working for callers (e.g. the picker-preview highlight overlay).</p>
 */
public class StencilFormFramebuffer
{
    private Framebuffer framebuffer;

    private int index;
    private Map<Integer, Pair<Form, String>> indexMap = new HashMap<>();

    /* Asynchronous read-back, ref {bbs244} StencilFormFramebuffer.java:49/52/570-578. The
     * gizmo's trackball hover asks for a pick every frame; a synchronous glReadPixels there
     * stalls the pipeline on the very pass that just wrote the indices. Ref requests the
     * read instead and resolves it a frame later, keeping the map of the frame that issued
     * it (ausstehendeKarte) so a late result cannot be matched against a newer index map. */
    private StencilLeser leser;
    private Map<Integer, Pair<Form, String>> ausstehendeKarte;

    /** Whether {@link #pickAsync} delivered a result that {@link #aufloesen} then applied. */
    private boolean asyncErgebnis;

    /* GPU render-pass attachments (1.21.11): device-owned colour + depth the picker draws render into. */
    private GpuTexture colorTexture;
    private GpuTextureView colorView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private int gpuWidth = -1;
    private int gpuHeight = -1;

    /* Raw-GL framebuffer used purely to glReadPixels the colour texture (the mapped API has no 1-pixel read). */
    private int readFbo = -1;

    /** Reused readback buffer for the tolerance region pick (grows as needed). */
    private FloatBuffer pickBuffer;

    public Framebuffer getFramebuffer()
    {
        return this.framebuffer;
    }

    /**
     * Off-screen colour the hover highlight for THIS viewport is rendered into, before the caller blits it
     * back over its area. Owned here rather than by BBSPickerRenderer because the blit is a RECORDED GUI
     * element: with a single shared target, two live viewports (a form editor opened over the film editor)
     * would both write it during the frame and both blits would then composite whatever the second one left.
     */
    private GpuTexture highlightTex;
    private GpuTextureView highlightView;
    private int highlightWidth = -1;
    private int highlightHeight = -1;

    /** (Re)build this viewport's highlight target at {@code w}x{@code h}. Cheap no-op while unchanged. */
    public GpuTextureView ensureHighlightTarget(int w, int h)
    {
        if (this.highlightView != null && this.highlightWidth == w && this.highlightHeight == h)
        {
            return this.highlightView;
        }

        this.releaseHighlightTarget();

        this.highlightTex = RenderSystem.getDevice().createTexture("bbs_stencil_highlight",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST,
            GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        this.highlightView = RenderSystem.getDevice().createTextureView(this.highlightTex);

        this.highlightWidth = w;
        this.highlightHeight = h;

        return this.highlightView;
    }

    /** Raw GL id of this viewport's highlight texture, for the recorded {@code texturedBox(int,...)} blit. */
    public int getHighlightGlId()
    {
        return this.highlightTex == null ? -1 : ((GlTexture) this.highlightTex).glId();
    }

    public int getHighlightWidth()
    {
        return this.highlightWidth;
    }

    public int getHighlightHeight()
    {
        return this.highlightHeight;
    }

    private void releaseHighlightTarget()
    {
        if (this.highlightView != null)
        {
            this.highlightView.close();
            this.highlightView = null;
        }

        if (this.highlightTex != null)
        {
            this.highlightTex.close();
        }

        this.highlightWidth = -1;
        this.highlightHeight = -1;
    }

    /** This target's picking colour texture — the one ITS index colours were rendered into. */
    public GpuTextureView getPickColorView()
    {
        return this.colorView;
    }

    public int getPickWidth()
    {
        return this.gpuWidth;
    }

    public int getPickHeight()
    {
        return this.gpuHeight;
    }

    public int getIndex()
    {
        return this.index;
    }

    public Pair<Form, String> getPicked()
    {
        return this.indexMap.get(this.index);
    }

    /** The id the last pass drew {@code bone} of {@code form} with, or 0 when it wasn't drawn. */
    public int indexOf(Form form, String bone)
    {
        for (Map.Entry<Integer, Pair<Form, String>> entry : this.indexMap.entrySet())
        {
            Pair<Form, String> pair = entry.getValue();

            if (pair.a == form && pair.b.equals(bone))
            {
                return entry.getKey();
            }
        }

        return 0;
    }

    public void setup(Link id)
    {
        if (this.framebuffer != null)
        {
            return;
        }

        this.framebuffer = BBSModClient.getFramebuffers().getFramebuffer(id, (framebuffer) ->
        {
            Texture texture = new Texture();

            texture.setSize(2, 2);
            texture.setFilter(GL11.GL_NEAREST);
            texture.setWrap(GL13.GL_CLAMP_TO_EDGE);

            /*
             * 26.3 has no renderbuffer face: the depth attachment is a device texture, and this
             * fork's only depth format is DEPTH_F24 -- no combined depth/stencil. The stencil side
             * is therefore not attached to this framebuffer; callers that need a stencil read it
             * from the GUI pass they are already inside.
             */
            Texture depth = new Texture();

            depth.setFormat(TextureFormat.DEPTH_F24);
            depth.setSize(2, 2);

            framebuffer.deleteTextures().attach(texture, GL30.GL_COLOR_ATTACHMENT0);
            framebuffer.attach(depth, TextureFormat.DEPTH_F24.attachment);
            framebuffer.unbind();        });
    }

    public void resizeGUI(int w, int h)
    {
        float scale = BBSModClient.getGUIScale();

        this.resize(Math.round(w * scale), Math.round(h * scale));
    }

    public void resize(int w, int h)
    {
        if (this.framebuffer != null)
        {
            this.framebuffer.resize(w, h);
        }
    }

    /**
     * (Re)build the device colour/depth render-pass attachments to match the current raw-GL stencil texture
     * size. The picker pass needs depth (nearer bones must occlude farther ones for a correct pick). Cheap
     * no-op while the size is unchanged.
     */
    private void ensureGpuTargets()
    {
        Texture texture = this.framebuffer.getMainTexture();
        int w = Math.max(1, texture.width);
        int h = Math.max(1, texture.height);

        if (this.colorView != null && this.gpuWidth == w && this.gpuHeight == h)
        {
            return;
        }

        this.releaseGpuTargets();

        this.colorTexture = RenderSystem.getDevice().createTexture("bbs_stencil_color",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST,
            GpuFormat.RGBA8_UNORM, w, h, 1, 1);
        this.colorView = RenderSystem.getDevice().createTextureView(this.colorTexture);

        this.depthTexture = RenderSystem.getDevice().createTexture("bbs_stencil_depth",
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST, GpuFormat.D32_FLOAT, w, h, 1, 1);
        this.depthView = RenderSystem.getDevice().createTextureView(this.depthTexture);

        this.gpuWidth = w;
        this.gpuHeight = h;
    }

    /**
     * Begin a picking pass: clear the colour (transparent black = index 0) and depth, then point
     * {@link BBSPickerRenderer} at this target so the form/model picker draws land here. The render pass itself
     * loads (does not clear), so every form/bone accumulates with depth testing. The 1.21.1 equivalent was
     * {@code framebuffer.applyClear()} + a raw {@code glBindFramebuffer}.
     */
    public void apply()
    {
        this.ensureGpuTargets();

        mchorse.bbs_mod.graphics.PassGuard.encoder()
            .clearColorAndDepthTextures(this.colorTexture, new org.joml.Vector4f(0.0F, 0.0F, 0.0F, 0.0F), this.depthTexture, 0.0D);

        BBSPickerRenderer.setRenderTarget(this.colorView, this.depthView);
        mchorse.bbs_mod.graphics.PickZiel.anmelden(this.colorView, this.depthView);
    }

    public void pickGUI(UIContext context, Area area)
    {
        this.pickGUI(context.mouseX - area.x, area.h - context.mouseY + area.y);
    }

    /** {@link #pickGUI(UIContext, Area)} with a gizmo-handle hover tolerance
     *  ({@code radius} in GUI pixels; ids in {@code [1, handleMax]} grab from nearby). */
    public void pickGUI(UIContext context, Area area, int radius, int handleMax)
    {
        float scale = BBSModClient.getGUIScale();
        int x = Math.round((context.mouseX - area.x) * scale);
        int y = Math.round((area.h - context.mouseY + area.y) * scale);

        this.pick(x, y, Math.round(radius * scale), handleMax);
    }

    public void pickGUI(int x, int y)
    {
        float scale = BBSModClient.getGUIScale();

        this.pick(Math.round(x * scale), Math.round(y * scale));
    }

    public void pick(int x, int y)
    {
        /* Outside the attachment there is nothing to sample, and a degenerate target (the film
         * preview reports 0x0 for a frame while its custom size is being applied) must not reach
         * GL at all. */
        if (this.colorTexture == null
            || x < 0 || y < 0 || x >= this.gpuWidth || y >= this.gpuHeight)
        {
            this.index = 0;

            return;
        }

        this.bindReadFbo();

        try (MemoryStack stack = MemoryStack.stackPush(); PixelPackState pack = PixelPackState.push())
        {
            FloatBuffer floats = stack.mallocFloat(4);

            GL11.glReadPixels(x, y, 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, floats);

            /* TODO: make other channels work */
            int r = (int) (floats.get() * 255F);
            int g = (int) (floats.get() * 255F);
            int b = (int) (floats.get() * 255F);
            int a = (int) (floats.get() * 255F);

            this.index = a < 1F ? 0 : r | (g << 8) | (b << 16);
        }

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    /**
     * The mapped render pass wrote into the device colour texture through the backend's own FBO. Attach that
     * texture's GL id to our private read FBO so {@code glReadPixels} can sample it. Caller unbinds.
     */
    private void bindReadFbo()
    {
        if (this.readFbo < 0)
        {
            this.readFbo = GL30.glGenFramebuffers();
        }

        int glId = ((GlTexture) this.colorTexture).glId();

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.readFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, glId, 0);
    }

    /**
     * Pick, but let ids in {@code [1, handleMax]} (the gizmo's handles) grab from
     * nearby: search a {@code radius}-pixel disc around the cursor and take the
     * <em>nearest</em> such id, so a thin line captures when the cursor is beside
     * it — the way a typical 3D gizmo hovers. Anything outside that id range (form
     * parts / bones) still resolves at the exact pixel under the cursor, so only
     * the handles get the tolerance. {@code radius} is in framebuffer pixels;
     * {@code radius <= 0} falls back to the plain single-pixel {@link #pick}.
     */
    /**
     * Request the index read without waiting for it (ref StencilFormFramebuffer.java:516-538).
     * The result lands in {@link #getIndex()} / {@link #getIndexMap()} once
     * {@link #hasPickedOhneWarten()} or the synchronous {@code pick} resolves it.
     */
    public void pickAsync(int x, int y, int radius, int handleMax)
    {
        this.asyncErgebnis = false;

        if (radius <= 0 || this.colorTexture == null || this.gpuWidth <= 0 || this.gpuHeight <= 0)
        {
            return;
        }

        /* The previous request must leave the buffer before it is reused. */
        this.aufloesen(true);

        int[] lage = StencilAuswertung.region(this.gpuWidth, this.gpuHeight, x, y, radius, handleMax);

        if (lage == null)
        {
            this.index = 0;

            return;
        }

        if (PICK_LOGGED.add(System.identityHashCode(this)))
        {
            System.out.println("[BBS pick] async w=" + Math.max(1, lage[2]) + " h=" + Math.max(1, lage[3])
                + " x=" + x + " y=" + y);
        }

        /* The DEVICE colour texture, not the legacy BBS framebuffer's main texture: the picker pass
         * renders into this one (see apply/ensureGpuTargets). Reading the other returned zeros. */
        this.leser().anfordern(this.colorTexture, lage);
    }

    private static final java.util.Set<Integer> PICK_LOGGED = new java.util.HashSet<>();

    /** Resolve a pending asynchronous read (ref StencilFormFramebuffer.java:540-560). */
    private void aufloesen(boolean warten)
    {
        if (this.leser == null || !this.leser.ausstehend())
        {
            return;
        }

        Map<Integer, Pair<Form, String>> karte = this.ausstehendeKarte == null ? new HashMap<>() : this.ausstehendeKarte;
        int ergebnis = this.leser.aufloesen(warten,
            (daten, lage) -> StencilAuswertung.auswerten(this.gpuWidth, this.gpuHeight, daten, lage, karte));

        if (ergebnis == StencilLeser.KEIN_ERGEBNIS)
        {
            return;
        }

        /* The index belongs to the frame that issued the read, and so does its map. */
        this.ausstehendeKarte = this.indexMap;
        this.indexMap = karte;
        this.index = ergebnis;
        this.asyncErgebnis = true;
    }

    private StencilLeser leser()
    {
        if (this.leser == null)
        {
            this.leser = new StencilLeser();
        }

        return this.leser;
    }

    /** The index map of the frame that produced the current index (ref :196). */
    public Map<Integer, Pair<Form, String>> getIndexMap()
    {
        return this.indexMap;
    }

    /** Whether a pick landed, resolving a pending asynchronous read without blocking (ref :215-220). */
    public boolean hasPickedOhneWarten()
    {
        this.aufloesen(false);

        return this.index > 0;
    }

    public void pick(int x, int y, int radius, int handleMax)
    {
        if (radius <= 0 || this.colorTexture == null)
        {
            this.pick(x, y);

            return;
        }

        /* Same request/await split ref uses (pickAsync :516, aufloesen(true) :526): the read
         * is issued through the async reader and waited for here, so the callers keep their
         * synchronous contract. Falls through to the glReadPixels body below only when the
         * reader produced nothing, which keeps a broken read-back from silently disabling
         * picking entirely. */
        this.pickAsync(x, y, radius, handleMax);
        this.aufloesen(true);

        if (this.asyncErgebnis)
        {
            return;
        }

        if (this.colorTexture == null || this.gpuWidth <= 0 || this.gpuHeight <= 0)
        {
            this.index = 0;

            return;
        }

        /* All of this is computed in long and clamped to the attachment before it reaches GL.
         * The int version overflowed: a caller that divides by a zero-sized viewport hands in
         * x/y = (int) Infinity = Integer.MAX_VALUE, and then `x + radius` wraps negative while
         * `x1 - x0 + 1` wraps back to a small POSITIVE width — which slipped past the `w <= 0`
         * guard and asked the driver for a region that did not match the buffer we sized for it,
         * so glReadPixels wrote past the end (EXCEPTION_ACCESS_VIOLATION in the GL driver). */
        long cx = MathUtils.clamp((long) x, 0L, this.gpuWidth - 1L);
        long cy = MathUtils.clamp((long) y, 0L, this.gpuHeight - 1L);
        long r = Math.min((long) radius, Math.max(this.gpuWidth, this.gpuHeight));

        int x0 = (int) Math.max(0L, cx - r);
        int y0 = (int) Math.max(0L, cy - r);
        int x1 = (int) Math.min(this.gpuWidth - 1L, cx + r);
        int y1 = (int) Math.min(this.gpuHeight - 1L, cy + r);
        int w = x1 - x0 + 1;
        int h = y1 - y0 + 1;

        if (w <= 0 || h <= 0)
        {
            this.index = 0;

            return;
        }

        /* The centre the nearest-handle search measures from, after the same clamping. */
        x = (int) cx;
        y = (int) cy;

        int needed = w * h * 4;

        /* A large tolerance × GUI scale can make this region far bigger than the
         * LWJGL frame stack holds, so read into a cached heap buffer instead. */
        if (this.pickBuffer == null || this.pickBuffer.capacity() < needed)
        {
            this.pickBuffer = BufferUtils.createFloatBuffer(needed);
        }

        FloatBuffer floats = this.pickBuffer;

        floats.clear();

        this.bindReadFbo();

        /* The pack state is ambient and vanilla leaves GL_PACK_ROW_LENGTH set behind it (see
         * PixelPackState) — without pinning it here the driver writes rowLength pixels per row
         * into a buffer sized for w of them and takes the process down with it. */
        try (PixelPackState pack = PixelPackState.push())
        {
            GL11.glReadPixels(x0, y0, w, h, GL11.GL_RGBA, GL11.GL_FLOAT, floats);
        }

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);

        {
            int centerId = 0;
            int nearestHandle = 0;
            long nearestDist = Long.MAX_VALUE;
            long radiusSq = (long) radius * radius;

            for (int py = 0; py < h; py++)
            {
                for (int px = 0; px < w; px++)
                {
                    int base = (py * w + px) * 4;

                    if ((int) (floats.get(base + 3) * 255F) < 1)
                    {
                        continue;
                    }

                    int id = (int) (floats.get(base) * 255F)
                        | ((int) (floats.get(base + 1) * 255F) << 8)
                        | ((int) (floats.get(base + 2) * 255F) << 16);
                    int fx = x0 + px;
                    int fy = y0 + py;

                    if (fx == x && fy == y)
                    {
                        centerId = id;
                    }

                    if (id >= 1 && id <= handleMax)
                    {
                        long dx = fx - x;
                        long dy = fy - y;
                        long dist = dx * dx + dy * dy;

                        if (dist <= radiusSq && dist < nearestDist)
                        {
                            nearestDist = dist;
                            nearestHandle = id;
                        }
                    }
                }
            }

            this.index = nearestHandle != 0 ? nearestHandle : centerId;
        }
    }

    public void unbind(StencilMap map)
    {
        this.unbind();

        this.indexMap.clear();
        this.indexMap.putAll(map.indexMap);
    }

    public void unbind()
    {
        BBSPickerRenderer.clearRenderTarget();
        mchorse.bbs_mod.graphics.PickZiel.abmelden();
    }

    public void clearPicking()
    {
        this.index = 0;
        this.indexMap.clear();
    }

    /** Nothing under the cursor, while what the pass drew stays known (for {@link #indexOf}). */
    public void clearIndex()
    {
        this.index = 0;
    }

    public boolean hasPicked()
    {
        return this.index > 0;
    }

    private void releaseGpuTargets()
    {
        this.releaseHighlightTarget();

        if (this.colorView != null)
        {
            this.colorView.close();
            this.colorView = null;
        }

        if (this.colorTexture != null)
        {
            this.colorTexture.close();
            this.colorTexture = null;
        }

        if (this.depthView != null)
        {
            this.depthView.close();
            this.depthView = null;
        }

        if (this.depthTexture != null)
        {
            this.depthTexture.close();
            this.depthTexture = null;
        }
    }

    /**
     * Arbeitsplatz geschlossen: die eigenen Bildpaare loeschen — der Puffer selbst gehoert dem
     * FramebufferManager und bleibt stehen (ref: {@code StencilFormFramebuffer#freigeben}).
     *
     * <p>Die Groessenmerker fallen mit, sonst haelt ein spaeteres {@code resize(w, h)} die
     * Zielgroesse fuer vorhanden und legt keine Texturen neu an — der Picker zeichnete dann in
     * geschlossene Views.</p>
     */
    public void freigeben()
    {
        this.releaseGpuTargets();

        this.gpuWidth = -1;
        this.gpuHeight = -1;
    }
}
