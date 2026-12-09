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
    public static RenderPipeline register(RenderPipeline pipeline)
    {
        RenderPipelines.register(pipeline);

        /* 26.3 compiles EVERY registered pipeline during the shader reload, and one failure aborts the whole
         * reload -- no fonts, no atlases, a black screen with a single stack that points at the engine rather
         * than at the shader we got wrong. Compiling here as well costs nothing (the cache is keyed by the
         * pipeline) and turns that into one line naming the pipeline, with the real GLSL error attached.
         *
         * <p>Registration is deliberately NOT rolled back on failure: an unregistered pipeline throws
         * "Failed to find or load pipeline" from inside a frame, which is much harder to attribute. The
         * caller-side fallbacks (getPixelArtProgram, the model layer getters) are what keep drawing alive. */
        try
        {
            RenderSystem.getCompiledPipeline(pipeline);
        }
        catch (Throwable t)
        {
            LOGGER.error("[BBS shaders] pipeline {} does not compile; 26.3 will abort the whole shader reload "
                + "unless it stops being registered (see BBSShaders' registration sites)", pipeline.getLocation(), t);
        }

        return pipeline;
    }

    private RenderPipelinesAccess()
    {}
}