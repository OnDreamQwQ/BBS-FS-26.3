/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.oit.OitRenderPassProvider;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.resources.Identifier;

public final class BBSTransparency
implements AutoCloseable {
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<PipelineKey, RenderPipeline>();
    private static final ThreadLocal<BBSTransparency> CURRENT = new ThreadLocal();
    private final BBSTransparency previous = CURRENT.get();
    private final OitStage stage;
    private final OitRenderPassProvider.Parameters parameters;

    public static boolean shouldRender(BBSShader.DrawState state) {
        return BBSTransparency.shouldRender(state.blend().isPresent());
    }

    public static boolean shouldRender(RenderPipeline pipeline) {
        return BBSTransparency.shouldRender(pipeline.getColorTargetStates().stream().anyMatch(state -> state != null && state.blendFunction().isPresent()));
    }

    private static boolean shouldRender(boolean translucent) {
        BBSTransparency current = CURRENT.get();
        return current == null || translucent == (current.stage != null);
    }

    public static void offscreen(Runnable draw) {
        BBSTransparency previous = CURRENT.get();
        CURRENT.remove();
        try {
            draw.run();
        }
        finally {
            CURRENT.set(previous);
        }
    }

    public static RenderPass createPass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, GpuTextureView depth) {
        BBSTransparency current = CURRENT.get();
        return current == null || current.stage == null ? encoder.createRenderPass(label, color, Optional.empty(), depth, OptionalDouble.empty()) : OitRenderPassProvider.createRenderPass((OitStage)current.stage, label, (OitRenderPassProvider.Parameters)current.parameters);
    }

    public static RenderPipeline pipeline(RenderPipeline source) {
        BBSTransparency current = CURRENT.get();
        if (current == null || current.stage == null) {
            return source;
        }
        return PIPELINES.computeIfAbsent(new PipelineKey(source, current.stage), key -> new Pipeline((PipelineKey)key, PIPELINES.size()));
    }

    private static RenderPipeline.Snippet snippet(OitStage stage) {
        return switch (stage) {
            default -> throw new MatchException(null, null);
            case OitStage.DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
            case OitStage.TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
            case OitStage.ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
        };
    }

    private static ShaderDefines defines(PipelineKey key) {
        ShaderDefines defines = key.source().getShaderDefines().withOverrides(BBSTransparency.snippet(key.stage()).shaderDefines().orElse(ShaderDefines.EMPTY));
        if (((ColorTargetState)key.source().getColorTargetStates().getFirst()).blendFunction().filter(blend -> blend.equals((Object)BlendFunction.ADDITIVE) || blend.equals((Object)BlendFunction.LIGHTNING) || blend.equals((Object)BlendFunction.GLINT)).isPresent()) {
            defines = defines.withOverrides(ShaderDefines.builder().define("OIT_ADDITIVE").build());
        }
        return defines;
    }

    private static List<BindGroupLayout> layouts(PipelineKey key) {
        ArrayList<BindGroupLayout> layouts = new ArrayList<BindGroupLayout>(key.source().getBindGroupLayouts());
        for (BindGroupLayout layout : BBSTransparency.snippet(key.stage()).bindGroupLayouts().orElse(List.of())) {
            if (layouts.contains(layout)) continue;
            layouts.add(layout);
        }
        return layouts;
    }

    private static Map<ShaderType, Identifier> shaders(RenderPipeline source) {
        EnumMap<ShaderType, Identifier> shaders = new EnumMap<ShaderType, Identifier>(source.getShaders());
        if (Identifier.withDefaultNamespace((String)"core/glint").equals(shaders.get(ShaderType.FRAGMENT))) {
            shaders.put(ShaderType.FRAGMENT, Identifier.fromNamespaceAndPath((String)"bbs", (String)"core/oit_glint"));
        }
        return shaders;
    }

    private static DepthStencilState depth(RenderPipeline source) {
        DepthStencilState depth = source.getDepthStencilState();
        return depth == null ? null : new DepthStencilState(depth.depthTest(), false, depth.depthBiasScaleFactor(), depth.depthBiasConstant());
    }

    private static ColorTargetState[] targets(PipelineKey key) {
        RenderPipeline.Snippet snippet = BBSTransparency.snippet(key.stage());
        return Arrays.copyOf(snippet.colorTargetStates(), snippet.activeColorTargetStateCount());
    }

    public BBSTransparency(OitStage stage, OitRenderPassProvider.Parameters parameters) {
        this.stage = stage;
        this.parameters = parameters;
        CURRENT.set(this);
    }

    @Override
    public void close() {
        CURRENT.set(this.previous);
    }

    private record PipelineKey(RenderPipeline source, OitStage stage) {
    }

    private static final class Pipeline
    extends RenderPipeline {
        private Pipeline(PipelineKey key, int index) {
            super(Identifier.fromNamespaceAndPath((String)"bbs", (String)("pipeline/oit/" + index)), BBSTransparency.shaders(key.source()), BBSTransparency.defines(key), BBSTransparency.layouts(key), BBSTransparency.targets(key), BBSTransparency.depth(key.source()), key.source().getPolygonMode(), key.source().isCull(), (VertexFormat[])key.source().getVertexFormatBindings().toArray(VertexFormat[]::new), key.source().getPrimitiveTopology(), key.source().pushConstantSize(), key.source().getSortKey());
        }
    }
}

