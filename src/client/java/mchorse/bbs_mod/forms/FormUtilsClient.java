package mchorse.bbs_mod.forms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelBaker;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import org.slf4j.Logger;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.LightForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.forms.renderers.AnchorFormRenderer;
import mchorse.bbs_mod.forms.renderers.BillboardFormRenderer;
import mchorse.bbs_mod.forms.renderers.BlockFormRenderer;
import mchorse.bbs_mod.forms.renderers.ExtrudedFormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.api.client.events.FormRenderEvents;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.FramebufferFormRenderer;
import mchorse.bbs_mod.forms.renderers.ItemFormRenderer;
import mchorse.bbs_mod.forms.renderers.LabelFormRenderer;
import mchorse.bbs_mod.forms.renderers.LightFormRenderer;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.StructureFormRenderer;
import mchorse.bbs_mod.forms.renderers.TrailFormRenderer;
import mchorse.bbs_mod.forms.renderers.VanillaParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.VideoFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import java.util.Collections;
import java.util.WeakHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.Set;
import java.util.Stack;

public class FormUtilsClient
{
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Render failures already reported, keyed by form class, exception class and throw
     * site. Rendering runs every frame, so an unguarded log buries the game in one
     * repeating stack trace — which is why this used to be a silent catch, and why
     * thousands of lines of IK, physics and material code could fail invisibly.
     */
    private static final Set<String> reportedRenderFailures = new HashSet<>();

    /** [BBS-TEX] carrier sampling, once per (form, carrier). See CustomVertexConsumerProvider. */
    private static final Set<String> reportedCarriers = new HashSet<>();

    private static Map<Class, IFormRendererFactory> map = new WeakHashMap<>();
    private static CustomVertexConsumerProvider customVertexConsumerProvider;
    private static Stack<Form> currentForm = new Stack<>();

    private static CustomVertexConsumerProvider createProvider()
    {
        SequencedMap<RenderType, ByteBufferBuilder> layers = new Object2ObjectLinkedOpenHashMap<>();

        /* 26.3: Sheets no longer hands out RenderTypes - it only carries the atlas Identifiers
         * (SHULKER_SHEET / BANNER_SHEET / SHIELD_SHEET / CHEST_SHEET) and RenderTypes holds the
         * factories. Same layer, same atlas, just through the two halves it was split into. */
        assignAllocator(layers, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entitySolid(Sheets.BANNER_SHEET));
        /* TODO(1.21.11 render): the terrain layers are no longer RenderType factories —
         * RenderType.getSolid/getCutout/getCutoutMipped are gone and chunk terrain draws through
         * the ChunkSectionLayer enum's RenderPipelines instead. Forms that render real blocks (the
         * structure form) therefore fall through to the shared fallback buffer here, which flushes
         * on every layer switch and can lose depth between opaque layers. Pre-assignment was an
         * optimisation, so this only costs the pre-sizing until the terrain path is ported. */
        /* 26.3 dropped TexturedRenderLayers entirely. Each of these was the same
         * (factory, atlas) pair it used to wrap; beds / signs share the block atlas because 26.3
         * stopped giving them atlases of their own. */
        assignAllocator(layers, RenderTypes.itemTranslucent(TextureAtlas.LOCATION_ITEMS));
        assignAllocator(layers, RenderTypes.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entitySolid(Sheets.SHIELD_SHEET));
        assignAllocator(layers, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entityCutout(Sheets.SHULKER_SHEET));
        assignAllocator(layers, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        assignAllocator(layers, RenderTypes.entitySolid(Sheets.CHEST_SHEET));
        /* TODO(1.21.11 render): the glint layers (armor/item/entity/direct) and the water mask are no
         * longer RenderLayer factories — 1.21.5+ draws glint as a post-process. Pre-assigning an
         * allocator for them was only an optimisation, so dropping them costs nothing but the pre-sizing. */

        /* NOT APPLICABLE: BLOCK_DESTRUCTION_RENDER_LAYERS is gone from ModelBaker - block destruction is
         * no longer a RenderLayer table. Pre-sizing those allocators was only an optimisation, so the
         * provider below simply grows on demand; nothing is lost but the pre-allocation. */

        return new CustomVertexConsumerProvider(new ByteBufferBuilder(1536), layers);
    }

    /**
     * Fills the registry. Called by BBS while it initialises, and followed by the event that
     * lets addons add to it.
     *
     * <p>This used to be a static initialiser, which ran whenever something first touched the
     * class — a moment nobody chose and an addon could not aim at.</p>
     */
    public static void setup()
    {
        register(BillboardForm.class, BillboardFormRenderer::new);
        register(VideoForm.class, VideoFormRenderer::new);
        register(ExtrudedForm.class, ExtrudedFormRenderer::new);
        register(LabelForm.class, LabelFormRenderer::new);
        register(ModelForm.class, ModelFormRenderer::new);
        register(ParticleForm.class, ParticleFormRenderer::new);
        register(BlockForm.class, BlockFormRenderer::new);
        register(ItemForm.class, ItemFormRenderer::new);
        register(AnchorForm.class, AnchorFormRenderer::new);
        register(MobForm.class, MobFormRenderer::new);
        register(VanillaParticleForm.class, VanillaParticleFormRenderer::new);
        register(TrailForm.class, TrailFormRenderer::new);
        register(FramebufferForm.class, FramebufferFormRenderer::new);
        register(StructureForm.class, StructureFormRenderer::new);
        /* ref {bbs244} FormUtilsClient.java:124. A registered form without a renderer is an NPE at
         * every null-checkless FormUtilsClient.getRenderer(form) call site (gizmo axes of a selected
         * actor, getGizmoBoneEvaluatedRotation) - registry entry and renderer go together. */
        register(LightForm.class, LightFormRenderer::new);
    }

    /**
     * Forms must render into buffers of their own rather than into Minecraft's shared entity
     * consumers. Form renderers flush the provider themselves and install a {@link
     * CustomVertexConsumerProvider#hijackVertexFormat(java.util.function.Consumer)} hook that
     * overrides GL state (custom texture, picker shader, blending) per drawn layer. On the shared
     * provider that hook also fires for whatever the world or the GUI had buffered but not yet
     * drawn, so the state lands on somebody else's geometry — e.g. a mob form's custom texture
     * ends up on an unrelated layer instead of the mob, since it only applies to the first drawn
     * layer. Own buffers guarantee that everything drawn while the hook is installed belongs to
     * the form being rendered.
     */
    public static CustomVertexConsumerProvider getProvider()
    {
        /* Built on first use rather than while the mod initialises: it allocates the render
         * layers' buffers, and doing that before the game is ready is the kind of thing that
         * goes wrong in the game instead of in the build. */
        if (customVertexConsumerProvider == null)
        {
            customVertexConsumerProvider = createProvider();
        }

        return customVertexConsumerProvider;
    }

    /**
     * The collector carrier, for a caller that has a {@link
     * net.minecraft.client.renderer.SubmitNodeCollector} in hand — the GUI and item phases do, and
     * ref never gives them one (it registers a collector only for the world phases, see
     * BBSModClient). Geometry handed this way is submitted instead of buffered, so the frame graph
     * decides texture and order from the layer, which is what the retired immediate hook used to do
     * by hand. Deliberately NOT cached: a collector is per-pass, and a cached one would keep
     * submitting into a pass that is already over.
     */
    public static CustomVertexConsumerProvider getProvider(net.minecraft.client.renderer.SubmitNodeCollector sammler)
    {
        return new CustomVertexConsumerProvider(sammler);
    }

    /**
     * Give a layer its own buffer, and its colour-overlay twin one right behind it: a form drawing
     * with an overlay uses the twin instead (see {@link mchorse.bbs_mod.forms.renderers.utils.FormOverlay}),
     * and a layer that is not in this map falls into the shared buffer, which {@code Immediate.draw()}
     * flushes FIRST — which would put a structure's translucent blocks under its opaque ones.
     */
    private static void assignAllocator(SequencedMap<RenderType, ByteBufferBuilder> layers, RenderType layer)
    {
        assign(layers, layer);
        assign(layers, mchorse.bbs_mod.forms.renderers.utils.FormOverlay.withOverlay(layer));
    }

    private static void assign(SequencedMap<RenderType, ByteBufferBuilder> layers, RenderType layer)
    {
        if (layer == null || layers.containsKey(layer))
        {
            return;
        }

        /* 26.3: RenderType no longer knows its own expected buffer size (that moved to the
         * pipeline / RenderBuffers side), so this pre-sizes with the engine's small buffer and
         * lets ByteBufferBuilder grow. Keeping the map populated matters more than the exact
         * size: the insertion order of this SequencedMap decides the flush order, and a missing
         * opaque layer used to let translucent geometry flush first. */
        layers.put(layer, new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE));
    }

    public static <T extends Form> void register(Class<T> clazz, IFormRendererFactory<T> function)
    {
        map.put(clazz, function);
    }

    /**
     * The renderer registered for a form's own class, or for the nearest class it extends.
     *
     * <p>Without the walk up, extending one of BBS's forms bought nothing: the subclass
     * inherited the shape and the data and then drew as nothing at all, until it registered a
     * renderer that was usually a copy of its parent's.</p>
     */
    private static IFormRendererFactory findFactory(Class clazz)
    {
        while (clazz != null && clazz != Object.class)
        {
            IFormRendererFactory factory = map.get(clazz);

            if (factory != null)
            {
                return factory;
            }

            clazz = clazz.getSuperclass();
        }

        return null;
    }

    public static Form getCurrentForm()
    {
        return currentForm.isEmpty() ? null : currentForm.peek();
    }

    public static FormRenderer getRenderer(Form form)
    {
        if (form == null)
        {
            return null;
        }

        if (form.getRenderer() instanceof FormRenderer renderer)
        {
            return renderer;
        }

        IFormRendererFactory factory = findFactory(form.getClass());

        if (factory != null)
        {
            FormRenderer formRenderer = factory.create(form);

            form.setRenderer(formRenderer);

            return formRenderer;
        }

        return null;
    }

    public static void renderUI(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        BBSProfiler.count(BBSProfiler.Section.UI_PREVIEW_RENDERS);
        BBSProfiler.begin(BBSProfiler.Timer.UI_PREVIEWS);

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            renderer.renderUI(context, x1, y1, x2, y2);
        }

        BBSProfiler.end(BBSProfiler.Timer.UI_PREVIEWS);
    }

    /** The form's picture alone; see {@link FormRenderer#renderPreview}. */
    public static void renderPreview(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        BBSProfiler.count(BBSProfiler.Section.UI_PREVIEW_RENDERS);
        BBSProfiler.begin(BBSProfiler.Timer.UI_PREVIEWS);

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            renderer.renderPreview(context, x1, y1, x2, y2);
        }

        BBSProfiler.end(BBSProfiler.Timer.UI_PREVIEWS);
    }

    public static void render(Form form, FormRenderingContext context)
    {
        /* A form set to render last skips its turn here and draws when the pass closes its
         * scope — through this very method, so the events fire once, at the real draw. */
        if (FormRenderLast.postpone(form, context))
        {
            return;
        }

        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            /* [BBS-TEX] Which carrier this form came through, once per form class. While the
             * renderers move from the immediate carrier to the collector, this line is the
             * progress list: every form still on "immediate" is one that has not been switched. */
            String traeger = mchorse.bbs_mod.forms.FormSammler.aktiv() != null ? "collector" : "immediate";

            if (reportedCarriers.add(form.getClass().getName() + "|" + traeger))
            {
                LOGGER.info("[BBS-TEX] carrier={} form={}", traeger, form.getClass().getSimpleName());
            }

            currentForm.push(form);

            FormRenderingContext previous = FormRenderingContext.current;
            FormRenderingContext.current = context;

            FormRenderEvents.BEFORE.invoker().onFormRender(form, context);

            try
            {
                renderer.render(context);
            }
            catch (Exception e)
            {
                reportRenderFailure(form, e);
            }

            /* After the catch, so a listener that pushed something in BEFORE still gets to
             * pop it when the form's own renderer threw. */
            FormRenderEvents.AFTER.invoker().onFormRender(form, context);

            FormRenderingContext.current = previous;

            currentForm.pop();
        }
    }

    /**
     * Reports the first occurrence of each distinct render failure and drops the repeats.
     * The frame is still let through: a form that throws must not take the rest of the
     * scene with it, which is what the swallow was for.
     */
    private static void reportRenderFailure(Form form, Exception e)
    {
        StackTraceElement[] trace = e.getStackTrace();
        String key = form.getClass().getName() + "|" + e.getClass().getName() + "|" + (trace.length == 0 ? "" : trace[0].toString());

        if (reportedRenderFailures.add(key))
        {
            LOGGER.error("[BBS form] {} failed to render - further repeats of this failure are silenced.", form.getClass().getSimpleName(), e);
        }
    }

    public static IBoneHierarchy getBoneHierarchy(Form form)
    {
        FormRenderer renderer = getRenderer(form);

        return renderer == null ? null : renderer.getBoneHierarchy();
    }

    public static List<String> getBones(Form form)
    {
        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            return renderer.getBones();
        }

        return Collections.emptyList();
    }

    public static interface IFormRendererFactory <T extends Form>
    {
        public FormRenderer<T> create(T form);
    }
}
