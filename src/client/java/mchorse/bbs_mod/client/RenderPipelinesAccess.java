package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Access to the two pieces of {@code RenderPipelines} that 26.3 keeps private: the snippet BBS seeds its
 * debug-style pipelines from, and the registry insert.
 *
 * <p>Both are widened by {@code src/main/resources/bbs.aw.min} (official namespace), so this is a direct call
 * rather than reflection. That is deliberate: if the members are renamed, this class stops compiling instead of
 * throwing an {@code IllegalStateException} from inside a frame. (The previous reflective version existed only
 * because the access widener in this project used to be empty.)</p>
 *
 * <p>There is deliberately no fallback to an empty snippet: a snippet carries the shaders and bind groups, so an
 * empty one produces a pipeline without a shader and the failure surfaces far from here.</p>
 */
public final class RenderPipelinesAccess
{
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("BBS/shaders");

    /** {@code RenderPipelines.DEBUG_FILLED_SNIPPET} — private in 26.3, widened by the access widener. */
    public static final RenderPipeline.Snippet DEBUG_FILLED_SNIPPET = RenderPipelines.DEBUG_FILLED_SNIPPET;

    /**
     * {@code RenderPipelines.ENTITY_SNIPPET} — the vanilla entity contract (ENTITY vertex format, QUADS,
     * lightmap/overlay samplers, DynamicTransforms/Projection/Fog/LightDirections bind groups). BBS's model
     * shader is written against exactly that contract, so seeding from it is the only way the pipeline can
     * compile: the hand-built group list it replaced never matched the shader's std140 blocks, which is why
     * this pipeline came back null from {@code PipelineCache.get} and every form vanished.
     */
    public static final RenderPipeline.Snippet ENTITY_SNIPPET = RenderPipelines.ENTITY_SNIPPET;

    /** {@code ENTITY_SNIPPET} minus the directionally-lit blocks: Position/Color/UV0/UV2, Sampler0+Sampler2. */
    public static final RenderPipeline.Snippet ENTITY_NO_LIGHTMAP_SNIPPET = RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET;

    /** {@code RenderPipelines.GUI_TEXTURED_SNIPPET} - vanilla's textured-GUI contract: Position/UV0/Color
     * vertex format, DynamicTransforms + Projection + Sampler0. BBS's pixel-art layer swaps only the
     * fragment shader on top of it, so its varyings have to be vanilla's (texCoord0@0, vertexColor@1). */
    public static final RenderPipeline.Snippet GUI_TEXTURED_SNIPPET = RenderPipelines.GUI_TEXTURED_SNIPPET;

    /**
     * Register a custom pipeline with vanilla's registry, i.e. the map {@code RenderSystem.getCompiledPipeline}
     * consults. Skipping this is what produced {@code Failed to find or load pipeline bbs:pipeline/model}.
     */
    /** Pipelines registered so far, validated on the first client tick rather than at registration. */
    private static final java.util.List<RenderPipeline> REGISTERED = new java.util.ArrayList<>();

    private static boolean validated;

    public static RenderPipeline register(RenderPipeline pipeline)
    {
        /* Only record it: RenderPipelines.register itself needs the fallback pipeline cache, and the calls
         * arrive from BBSShaders' class initialisation, i.e. long before the device exists. Registering
         * there threw "Fallback pipeline cache not yet set" for every single pipeline, so none of them
         * reached the registry and the first draw of a form died with "Failed to find or load pipeline".
         * validateOnce() (first client tick) does the real registration. */
        REGISTERED.add(pipeline);

        return pipeline;
    }

    /**
     * Compile every registered pipeline once the client is up.
     *
     * <p>Deliberately NOT done inside {@link #register(RenderPipeline)}: those calls happen during
     * {@code BBSShaders}' class initialisation, which is earlier than the GPU device and the shader sources
     * are ready, so compiling there reports a failure for every pipeline whether or not the GLSL is fine.
     *
     * <p>Why compile at all: 26.3 compiles every registered pipeline during the shader reload and aborts the
     * whole reload on the first failure -- no fonts, no atlases, a black screen with a stack that points at
     * the engine. Doing it here (the cache is keyed by the pipeline, so it costs nothing twice) turns that
     * into one line naming the pipeline with the real GLSL error attached.
     */
    public static void validateOnce()
    {
        if (validated)
        {
            return;
        }

        validated = true;

        /* TEMP(debug): the engine compiles a registered pipeline through GameRenderer's shader source, which
         * looks the GLSL up as "<namespace>:shaders/core/<name>.vsh" in the reload's resource manager. Every
         * bbs pipeline came back with FileNotFoundException for a file that IS in the mod jar, so this says
         * whether the pack exposes our namespace to that manager at all. */
        try
        {
            net.minecraft.server.packs.resources.ResourceManager rm = net.minecraft.client.Minecraft.getInstance().getResourceManager();
            net.minecraft.resources.Identifier probe = net.minecraft.resources.Identifier.fromNamespaceAndPath("bbs", "shaders/core/model.vsh");
            java.util.Map<net.minecraft.resources.Identifier, ?> found = rm.listResources("shaders/core",
                id -> id.getNamespace().equals("bbs"));

            System.out.println("[BBS-RES] model.vsh present=" + rm.getResource(probe).isPresent()
                + " bbsShaders=" + found.size() + " sample=" + found.keySet().stream().findFirst().orElse(null));

            StringBuilder packs = new StringBuilder();
            for (net.minecraft.server.packs.PackResources pack : rm.listPacks().toList())
            {
                if (packs.length() > 0) packs.append(", ");
                packs.append(pack.packId());
            }
            System.out.println("[BBS-RES] packs=" + packs);
        }
        catch (Throwable t)
        {
            System.out.println("[BBS-RES] probe failed: " + t);
        }

        for (RenderPipeline pipeline : REGISTERED)
        {
            try
            {
                /* Deliberately NOT RenderPipelines.register(pipeline): that map is what the engine walks at
                 * every shader reload, and it compiles each entry with ITS shader source, which cannot read
                 * bbs:shaders/core/*. The reload then aborts on the first failure - no fonts, no atlases, a
                 * black screen - and prints 42 "Couldn't preload shader" lines we cannot fix from here.
                 * Nothing in the draw path needs the registry entry: RenderTypeFactory owns the pipeline
                 * object, and RenderSystem.getCompiledPipeline only consults the two PipelineCaches (see
                 * BBSPipelineCache.getCompiledPipelineNullable). */
                RenderSystem.getCompiledPipeline(pipeline);
            }
            catch (Throwable t)
            {
                LOGGER.error("[BBS shaders] pipeline {} does not compile; the engine would abort the whole "
                    + "shader reload over it", pipeline.getLocation(), t);
            }
        }
    }

    private RenderPipelinesAccess()
    {}
}