package mchorse.bbs_mod.utils.iris;

import net.irisshaders.iris.pipeline.IrisPipelines;
import net.irisshaders.iris.pipeline.programs.ShaderKey;
import net.irisshaders.iris.vertices.IrisVertexFormats;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;

public class IrisFormPipelines
{
    public static boolean isEntityFormat(VertexFormat format)
    {
        /* 26.3: iris renamed the entity format holder - IrisVertexFormats.ENTITY is the
         * POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL layout (plus the iris entity attributes). */
        return format == IrisVertexFormats.ENTITY;
    }

    public static void register(RenderPipeline pipeline, RenderPipeline source)
    {
        register(pipeline, source, true);
    }

    public static void register(RenderPipeline pipeline, RenderPipeline source, boolean depthWrite)
    {
        if (source != null)
        {
            /* Copy both maps, retaining Iris's hand and block-entity selection. */
            IrisPipelines.copyPipeline(source, pipeline);
        }
        else
        {
            /* Unlit textured forms use world programs, never a GUI override. */
            IrisPipelines.assignPipeline(pipeline, depthWrite ? ShaderKey.TEXTURED_COLOR : ShaderKey.TEXTURED_COLOR);
            /* NOT AVAILABLE: the shadow map list can no longer be reached - IrisPipelinesAccessor was removed
             * (no mixin entry, no callers). Restore shadow-pass assignment through IrisPipelines' own API
             * once it exposes one; until then this form does not draw into the shadow pass. */
        }
    }

    public static void registerColor(RenderPipeline pipeline)
    {
        IrisPipelines.assignPipeline(pipeline, ShaderKey.BASIC_COLOR);
        /* NOT AVAILABLE: same missing shadow-map hook as register(...) above - see that note. */
    }
}
