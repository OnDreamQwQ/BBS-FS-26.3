package mchorse.bbs_mod.graphics.shader;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.buffers.TransientMemory;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;

import net.minecraft.resources.Identifier;

/**
 * BBS2 shader description: uniform block layout, sampler list, vertex format and the
 * cached render pipelines derived from it.
 */
public final class BBSShader
{
    public static final String UNIFORM_BLOCK = "BBSShaderUniforms";

    private final Identifier id;
    private final Identifier source;
    private final List<String> defines;
    private final VertexFormat format;
    private final List<String> samplers;
    private final Map<String, BBSUniform> uniforms = new LinkedHashMap<>();
    private final Map<String, Integer> offsets = new LinkedHashMap<>();
    private final Map<PipelineKey, RenderPipeline> pipelines = new HashMap<>();

    /** One-shot per shader path, so a missing pipeline is visible once and not every frame. */
    private static final java.util.Set<String> pipelineLogged = new java.util.HashSet<>();
    private final BindGroupLayout layout;
    private final int uniformSize;

    public BBSShader(String name, VertexFormat format, List<String> samplers, BBSUniform... uniforms)
    {
        this(name, name, format, samplers, List.of(), uniforms);
    }

    public BBSShader(String name, String source, VertexFormat format, List<String> samplers, List<String> defines, BBSUniform... uniforms)
    {
        this.id = Identifier.fromNamespaceAndPath("bbs", "core/" + name);
        this.source = Identifier.fromNamespaceAndPath("bbs", "core/" + source);
        this.defines = List.copyOf(defines);
        this.format = format;
        this.samplers = List.copyOf(samplers);

        int offset = 0;

        for (BBSUniform uniform : uniforms)
        {
            if (this.uniforms.putIfAbsent(uniform.name(), uniform) != null)
            {
                throw new IllegalArgumentException("Duplicate uniform: " + uniform.name());
            }

            int alignment = uniform.type().alignment;

            offset = (offset + alignment - 1) / alignment * alignment;

            this.offsets.put(uniform.name(), offset);

            offset += uniform.type().size;
        }

        this.uniformSize = (offset + 15) / 16 * 16;

        BindGroupLayout.Builder layout = BindGroupLayout.builder();

        if (this.uniformSize > 0)
        {
            layout.withUniform(UNIFORM_BLOCK, UniformType.UNIFORM_BUFFER);
        }

        for (String sampler : this.samplers)
        {
            layout.withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER);
        }

        this.layout = layout.build();

        this.pruefeInclude();
    }

    /**
     * The GLSL side of the uniform block lives in {@code assets/bbs/shaders/include/<source>_uniforms.glsl}
     * and the offsets are computed here, in Java. That split is a contract the compiler never checks:
     * reorder or retype a member on one side and the other keeps compiling while colours and
     * projection silently come out wrong.
     *
     * <p>So the include is read once, at shader-construction time, and its members are compared
     * name-by-name and type-by-type against {@link #uniforms}. Any difference throws with both
     * sequences printed - never a silent mismatch.</p>
     */
    private void pruefeInclude()
    {
        String datei = "assets/bbs/shaders/include/" + this.source.getPath().substring(this.source.getPath().lastIndexOf('/') + 1) + "_uniforms.glsl";
        String text = BBSShaderQuellen.leseInclude(datei);

        if (text == null)
        {
            throw new IllegalStateException("BBS shader " + this.id + " declares a uniform block but " + datei
                + " does not exist; add it or drop the uniforms (BBSShader.uniforms is not empty)");
        }

        List<String> erwartet = new ArrayList<>();
        List<String> gefunden = BBSShaderQuellen.blockMitglieder(text);

        for (BBSUniform uniform : this.uniforms.values())
        {
            erwartet.add(BBSShaderQuellen.glslTyp(uniform.type()) + " " + uniform.name());
        }

        if (!erwartet.equals(gefunden))
        {
            throw new IllegalStateException("BBS shader " + this.id + " uniform block mismatch in " + datei
                + "\n  Java (BBSUniform[]): " + erwartet
                + "\n  GLSL (std140):       " + gefunden);
        }
    }

    public Identifier getId()
    {
        return this.id;
    }

    public VertexFormat getVertexFormat()
    {
        return this.format;
    }

    public List<String> getSamplers()
    {
        return this.samplers;
    }

    public BBSUniform getUniform(String name)
    {
        return this.uniforms.get(name);
    }

    public Map<String, Integer> getUniformOffsets()
    {
        return Collections.unmodifiableMap(this.offsets);
    }

    public Parameters snapshot()
    {
        ByteBuffer buffer = ByteBuffer.allocate(this.uniformSize).order(ByteOrder.nativeOrder());

        for (Map.Entry<String, BBSUniform> entry : this.uniforms.entrySet())
        {
            entry.getValue().write(buffer, this.offsets.get(entry.getKey()));
        }

        return new Parameters(buffer.asReadOnlyBuffer().order(ByteOrder.nativeOrder()));
    }

    public Parameters transform(Parameters parameters, Matrix4fc projection, Matrix4fc modelView)
    {
        ByteBuffer data = ByteBuffer.allocate(this.uniformSize).order(ByteOrder.nativeOrder());

        data.put(parameters.data()).flip();

        this.transformMatrix(data, "ProjMat", projection);
        this.transformMatrix(data, "ModelViewMat", modelView);

        Integer offset = this.offsets.get("NormalMat");

        if (offset != null)
        {
            float[] values = new float[9];

            for (int i = 0; i < values.length; i++)
            {
                values[i] = data.getFloat(offset + (i / 3 * 4 + i % 3) * 4);
            }

            Matrix3f normal = new Matrix3f(modelView).invert().transpose().mul(new Matrix3f().set(values));
            BBSUniform uniform = BBSUniform.matrix("NormalMat", values);

            uniform.set(normal);
            uniform.write(data, offset);
        }

        return new Parameters(data.asReadOnlyBuffer().order(ByteOrder.nativeOrder()));
    }

    private void transformMatrix(ByteBuffer data, String name, Matrix4fc transform)
    {
        Integer offset = this.offsets.get(name);

        if (offset != null)
        {
            float[] values = new float[16];

            for (int i = 0; i < values.length; i++)
            {
                values[i] = data.getFloat(offset + i * 4);
            }

            Matrix4f matrix = new Matrix4f(transform).mul(new Matrix4f().set(values));
            BBSUniform uniform = BBSUniform.matrix(name, values);

            uniform.set(matrix);
            uniform.write(data, offset);
        }
    }

    public RenderPipeline pipeline(DrawState state)
    {
        return this.pipeline(state, List.of(this.format));
    }

    public RenderPipeline pipeline(DrawState state, List<VertexFormat> formats)
    {
        return this.pipelines.computeIfAbsent(new PipelineKey(state, Collections.unmodifiableList(new ArrayList<>(formats))), key ->
        {
            RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(this.id.withPath("pipeline/bbs/" + this.id.getPath() + "/" + this.pipelines.size()))
                .withVertexShader(this.source)
                .withFragmentShader(this.source)
                .withPrimitiveTopology(state.topology())
                .withCull(state.cull())
                .withBindGroupLayout(this.layout)
                .withColorTargetState(new ColorTargetState(state.blend(), state.colorFormat(), state.colorMask()))
                .withDepthStencilState(state.depth());

            for (String define : this.defines)
            {
                builder.withShaderDefine(define);
            }

            for (int i = 0; i < key.formats().size(); i++)
            {
                VertexFormat format = key.formats().get(i);

                if (format == null)
                {
                    continue;
                }

                builder.withVertexBinding(i, format);
            }

            /* 2026-12-11: an unregistered pipeline is looked up by LOCATION in vanilla's registry, which is
             * what produced "Failed to find or load pipeline bbs:pipeline/bbs/core/texture_model/0" and
             * silently disabled the whole world lane. Registering records it for the first-tick validation
             * (RenderPipelinesAccess.validateOnce) and for the late-registration retry in BBSPipelineCache,
             * so a lazily built pipeline can still be resolved. */
            RenderPipeline pipeline = mchorse.bbs_mod.client.RenderPipelinesAccess.register(builder.build());

            if (!pipelineLogged.contains(this.id.getPath()))
            {
                pipelineLogged.add(this.id.getPath());
                org.slf4j.LoggerFactory.getLogger("BBS/shaders").info("[BBS mesh] pipeline built {} ({})",
                    pipeline.getLocation(), this.id);
            }

            return pipeline;
        });
    }

    public static final class Parameters
    {
        private final ByteBuffer data;

        private Parameters(ByteBuffer data)
        {
            this.data = data;
        }

        public ByteBuffer data()
        {
            return this.data.asReadOnlyBuffer().order(ByteOrder.nativeOrder());
        }

        public GpuBufferSlice upload(TransientMemory memory, long alignment)
        {
            ByteBuffer upload = memory.allocateCpu(this.data.remaining(), 16L);

            upload.put(this.data()).flip();

            return memory.uploadGpu(upload, alignment, 128);
        }
    }

    public record DrawState(PrimitiveTopology topology, boolean cull, Optional<BlendFunction> blend, Optional<DepthStencilState> depth, GpuFormat colorFormat, int colorMask)
    {}

    private record PipelineKey(DrawState state, List<VertexFormat> formats)
    {}
}
