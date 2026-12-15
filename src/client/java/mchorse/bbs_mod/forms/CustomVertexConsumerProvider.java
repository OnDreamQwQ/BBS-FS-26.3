package mchorse.bbs_mod.forms;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import com.mojang.blaze3d.systems.RenderSystem;

import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.client.renderer.MultiBufferSource;
import mchorse.bbs_mod.client.renderer.ImmediateBufferSource;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import java.util.SequencedMap;
import java.util.function.Consumer;
import java.util.function.Function;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
public class CustomVertexConsumerProvider implements MultiBufferSource.BufferSource
{
    private static Consumer<RenderType> runnables;

    private Function<VertexConsumer, VertexConsumer> substitute;
    private Function<RenderType, RenderType> layerMapper;
    private boolean ui;

    public static void drawLayer(RenderType layer)
    {
        if (runnables != null)
        {
            runnables.accept(layer);
        }
    }

    public static void hijackVertexFormat(Consumer<RenderType> runnable)
    {
        runnables = runnable;
    }

    public static void clearRunnables()
    {
        runnables = null;
    }

    /* [BBS-TEX] once-per-(form, origin, layer) sampling. The port keeps this while the form
     * renderers move from the immediate carrier to the collector: "implicit" means the request
     * names no texture and the layer alone decides it (what the retired hijack hook used to
     * override), "explicit" means the caller passed one (SofortZeichner). The list of implicit
     * forms is the work left; the list of explicit ones is what already carries its texture. */
    private static final java.util.Set<String> BBS_TEX_REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final org.slf4j.Logger BBS_TEX_LOG = com.mojang.logging.LogUtils.getLogger();

    public static void texturExplizit(String quelle)
    {
        texturProbe(quelle, true);
    }

    private static void texturImplizit(RenderType layer)
    {
        texturProbe(String.valueOf(layer), false);
    }

    private static void texturProbe(String detail, boolean explizit)
    {
        mchorse.bbs_mod.forms.forms.Form form = mchorse.bbs_mod.forms.FormUtilsClient.getCurrentForm();
        String art = form == null ? "-" : form.getClass().getSimpleName();
        String schluessel = art + "|" + explizit + "|" + detail;

        if (BBS_TEX_REPORTED.add(schluessel))
        {
            BBS_TEX_LOG.info("[BBS-TEX] form={} herkunft={} textur={} detail={}", art,
                explizit ? "explicit" : "implicit", explizit ? "yes" : "no", detail);
        }
    }

    private final MultiBufferSource.BufferSource buffers;

    /**
     * 26.3 has two ways a form's geometry reaches the frame: the immediate path this class was
     * originally built around, and the render-graph path, where the caller hands the collector
     * down and the vertices are written inside {@code submitCustomGeometry}'s body (see
     * {@code graphics.Blockmodell}). The collector rides along here so a caller that only has the
     * provider still has both. Exactly one of the two is set.
     */
    private final net.minecraft.client.renderer.SubmitNodeCollector sammler;

    public CustomVertexConsumerProvider(ByteBufferBuilder allocator, SequencedMap<RenderType, ByteBufferBuilder> layers)
    {
        this.buffers = new ImmediateBufferSource(layers, allocator);
        this.sammler = null;
    }

    /**
     * Provider for the submit path: it carries no immediate buffers, so {@link #getBuffer} and
     * the batch calls are not usable on it -- geometry goes through the collector.
     */
    public CustomVertexConsumerProvider(net.minecraft.client.renderer.SubmitNodeCollector sammler)
    {
        this.buffers = null;
        this.sammler = sammler;
    }

    public net.minecraft.client.renderer.SubmitNodeCollector sammler()
    {
        return this.sammler;
    }

    /**
     * True when this provider carries a collector instead of immediate buffers. The two carriers
     * differ in more than storage: an immediate provider is flushed by {@link #draw()}, a collector
     * provider has nothing to flush (the frame graph drains the collector), so every flush call
     * below has to stay a no-op in that mode.
     */
    public boolean sammlerModus()
    {
        return this.buffers == null;
    }

    /**
     * The tint in force right now, applied to one consumer; the raw consumer comes back when no
     * tint is set. Only meaningful while the provider still holds it -- inside a
     * {@code submitCustomGeometry} body use {@link #umfaerbungEinfrieren()} instead, because by
     * then the caller has already cleared it.
     */
    public VertexConsumer umfaerben(VertexConsumer verbraucher)
    {
        return this.substitute == null ? verbraucher : this.substitute.apply(verbraucher);
    }

    /**
     * Freezes the tint currently set, so it can be carried into a deferred body.
     *
     * <p>The body of a {@code submitCustomGeometry} runs later, when the frame graph builds the
     * frame; by then the caller has cleared the tint and {@link #umfaerben} would hand back the
     * raw consumer, silently dropping the form's colour. Freezing before submitting keeps the
     * colour in the closure instead of in this provider's state.</p>
     *
     * @return a function that tints a consumer, or passes it through untouched when no tint was
     *         set at submit time.
     */
    public Function<VertexConsumer, VertexConsumer> umfaerbungEinfrieren()
    {
        Function<VertexConsumer, VertexConsumer> eingefroren = this.substitute;

        if (eingefroren == null)
        {
            return (verbraucher) -> verbraucher;
        }

        return (verbraucher) ->
        {
            VertexConsumer umgefaerbt = eingefroren.apply(verbraucher);

            return umgefaerbt == null ? verbraucher : umgefaerbt;
        };
    }

    public void setSubstitute(Function<VertexConsumer, VertexConsumer> substitute)
    {
        this.substitute = substitute;
    }

    /**
     * Remap the layer a draw lands on (null result = keep the original). The mob form's
     * custom-texture feature routes its first body layer onto a layer carrying the form's own
     * texture — the per-layer replacement for 1.21.1's global texture bind.
     */
    public void setLayerMapper(Function<RenderType, RenderType> layerMapper)
    {
        this.layerMapper = layerMapper;
    }

    /**
     * Applies the installed layer mapper to a layer without going through {@link #getBuffer}.
     * The collector path needs this: it names its layer directly in
     * {@code submitCustomGeometry}, and without the mapped layer a form colour overlay would
     * silently be lost there.
     */
    public RenderType gemappt(RenderType renderType)
    {
        if (this.layerMapper != null)
        {
            RenderType mapped = this.layerMapper.apply(renderType);

            if (mapped != null)
            {
                return mapped;
            }
        }

        return renderType;
    }

    public void setUI(boolean ui)
    {
        this.ui = ui;
    }

    
    public VertexConsumer getBuffer(RenderType renderType)
    {
        if (this.buffers == null)
        {
            /* Submit-path provider: geometry goes through the collector, not through buffers.
             * Sample it, because this request names no texture of its own — whether it ends up
             * textured is decided by the layer alone, which is exactly the question the port has
             * to keep answering while the form renderers move to the collector. */
            texturImplizit(renderType);

            return null;
        }

        if (this.layerMapper != null)
        {
            RenderType mapped = this.layerMapper.apply(renderType);

            if (mapped != null)
            {
                renderType = mapped;
            }
        }

        VertexConsumer buffer = this.buffers.getBuffer(renderType);

        if (this.substitute != null)
        {
            VertexConsumer apply = this.substitute.apply(buffer);

            if (apply != null)
            {
                return apply;
            }
        }

        return buffer;
    }

    @Override
    public void endBatch()
    {
        if (this.buffers == null)
        {
            return;
        }

        this.buffers.endBatch();
    }

    @Override
    public void endBatch(RenderType renderType)
    {
        if (this.buffers == null)
        {
            return;
        }

        this.buffers.endBatch(renderType);
    }

    @Override
    public void endLastBatch()
    {
        if (this.buffers == null)
        {
            return;
        }

        this.buffers.endLastBatch();
    }

    /**
     * Translucent layers of buffered forms (blocks, items) defer into the frame's sorted
     * translucent queue instead of drawing immediately — otherwise their semi-transparent
     * pixels write depth mid-frame and occlude forms drawn after them. Active only when the
     * current form renderer published its sort origin (never in picking or UI paths).
     */
    
    public void draw(RenderType layer)
    {
        /* TODO(1.21.11 render): the deferred branch that used to live here retained the built
         * geometry in a VertexBuffer and handed it to FormTranslucentQueue. Both the buffer type
         * and the replay draw were removed by the GPU-pipeline rewrite, so the queue is disabled
         * on this branch (see FormTranslucentQueue) and every layer draws immediately. The colour
         * overlay needs nothing here either way: the layer a tinted form draws through IS the tinted
         * one (see FormOverlay#withOverlay), so the tint travels with the layer, not with a flag. */
        if (this.buffers == null)
        {
            return;
        }

        this.buffers.endBatch(layer);
    }

    
    public void draw()
    {
        if (this.buffers == null)
        {
            return;
        }

        this.buffers.endBatch();

        if (this.ui)
        {
            /* In 1.21.1 this forced the depth func back to GL_ALWAYS because stuff
             * rendered by a vertex consumer was resetting the depth func to GL_LESS.
             *
             * As of 1.21.5 the GPU-pipeline rewrite removed imperative GL state from
             * RenderSystem (RenderSystem.depthFunc is gone) — depth testing is now baked
             * into each RenderType's RenderPipeline via CompareOp. The UI layers
             * therefore have to carry a NO_DEPTH_TEST / GL_ALWAYS-equivalent pipeline
             * themselves; there is no longer a global func to "force back" here.
             *
             * TODO(1.21.11 render): verify at runtime. If UI vertex-consumer draws still
             * leak a depth func that hides later UI, encode CompareOp.NO_DEPTH_TEST
             * on the affected BBS UI RenderType pipelines (see BBSShaders) rather than
             * trying to mutate global state from here.
             */
        }
    }
}
