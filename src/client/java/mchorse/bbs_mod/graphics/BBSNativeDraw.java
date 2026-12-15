/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.BBSTransparency;
import mchorse.bbs_mod.graphics.shader.BBSNativePicker;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class BBSNativeDraw
implements BBSRenderCommand {
    private static final ThreadLocal<BBSNativeDraw> CURRENT = new ThreadLocal();
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<PipelineKey, RenderPipeline>();
    private static RenderBuffers buffers;
    private static FeatureRenderDispatcher renderer;
    private final PoseStack.Pose pose;
    private final BiConsumer<PoseStack, SubmitNodeCollector> submit;
    private final Environment environment;
    private final BBSShader.DrawState state;
    private final Color tint;
    private final int target;
    private final Settings settings;
    private final Map<BBSShader, GpuBufferSlice> pickerUniforms = new IdentityHashMap<BBSShader, GpuBufferSlice>();
    private Scope activeScope;
    private GpuTextureView originalTexture;

    public static VertexConsumer wrap(VertexConsumer consumer) {
        BBSNativeDraw draw = CURRENT.get();
        if (draw == null) {
            return consumer;
        }
        RecolorVertexConsumer tinted = new RecolorVertexConsumer(consumer, draw.tint);
        return draw.activeScope == null ? tinted : draw.activeScope.wrap(tinted);
    }

    public static int getPickingTarget() {
        BBSNativeDraw draw = CURRENT.get();
        return draw == null ? -1 : draw.target;
    }

    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    public static boolean draw(PreparedRenderType type, StagedVertexBuffer.ExecuteInfo info, RenderPass pass, RenderPipeline pipeline) {
        BBSNativeDraw draw = CURRENT.get();
        if (draw == null) {
            return false;
        }
        draw.drawLayer(type, info, pass, pipeline);
        return true;
    }

    public static void closeRenderer() {
        if (renderer != null) {
            renderer.close();
            renderer = null;
        }
        if (buffers != null) {
            buffers.fixedBufferPack().close();
            buffers.close();
            buffers = null;
        }
        PIPELINES.clear();
    }

    private static FeatureRenderDispatcher renderer() {
        if (renderer == null) {
            Minecraft minecraft = Minecraft.getInstance();
            buffers = new RenderBuffers(0);
            renderer = new FeatureRenderDispatcher(buffers, minecraft.getModelManager(), minecraft.getAtlasManager(), minecraft.font, minecraft.gameRenderer.gameRenderState());
        }
        return renderer;
    }

    private static GpuBufferSlice upload(CommandEncoder encoder, ByteBuffer data) {
        return encoder.transientMemory().uploadGpu(data, (long)RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), 128);
    }

    public BBSNativeDraw(PoseStack.Pose pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Environment environment, BBSShader.DrawState state, Color tint, int target) {
        this(pose, submit, environment, state, tint, target, new Settings(null, false, null));
    }

    public BBSNativeDraw(PoseStack.Pose pose, BiConsumer<PoseStack, SubmitNodeCollector> submit, Environment environment, BBSShader.DrawState state, Color tint, int target, Settings settings) {
        this.pose = pose.copy();
        this.submit = submit;
        this.environment = environment;
        this.state = state;
        this.tint = tint.copy();
        this.target = target;
        this.settings = settings;
    }

    @Override
    public BBSNativeDraw transform(Matrix4fc projection, Matrix4fc modelView) {
        Environment environment = new Environment((Matrix4fc)new Matrix4f(projection).mul(this.environment.projection()), (Matrix4fc)new Matrix4f(modelView).mul(this.environment.modelView()), this.environment.light0(), this.environment.light1(), this.environment.fogColor(), this.environment.fogEnvironmentalStart(), this.environment.fogEnvironmentalEnd(), this.environment.fogRenderDistanceStart(), this.environment.fogRenderDistanceEnd(), this.environment.inverseViewRotation());
        return new BBSNativeDraw(this.pose, this.submit, environment, this.state, this.tint, this.target, this.settings);
    }

    @Override
    public void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor) {
        List<BBSRenderCommand> children;
        if (CURRENT.get() != null) {
            throw new IllegalStateException("Native BBS draws cannot nest during preparation");
        }
        GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType projectionType = RenderSystem.getProjectionType();
        GpuBufferSlice fog = RenderSystem.getShaderFog();
        GpuBufferSlice lights = RenderSystem.getShaderLights();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        Matrix4f view = new Matrix4f(this.environment.inverseViewRotation()).invert();
        Matrix4f transform = new Matrix4f(this.environment.inverseViewRotation()).mul(this.environment.modelView());
        modelView.pushMatrix();
        modelView.set((Matrix4fc)view);
        CURRENT.set(this);
        try (Scope scope = this.settings.scope() == null ? null : this.settings.scope().get();){
            this.activeScope = scope;
            this.prepareUniforms(encoder, (Matrix4fc)view);
            PoseStack stack = new PoseStack();
            SubmitNodeStorage storage = new SubmitNodeStorage();
            stack.mulPose((Matrix4fc)transform);
            stack.mulPose((Matrix4fc)this.pose.pose());
            stack.last().normal().set((Matrix3fc)transform.normal(new Matrix3f()).mul((Matrix3fc)this.pose.normal()));
            try (BBSRenderContext context = new BBSRenderContext(this.environment.projection(), (Matrix4fc)view, this.state.colorFormat(), this.state.depth().isPresent());){
                context.setCull(this.state.cull());
                context.setColorMask(this.state.colorMask());
                context.setInverseViewRotation(this.environment.inverseViewRotation());
                context.setBlend(this.state.blend().orElse(null));
                context.setColor(this.tint.r, this.tint.g, this.tint.b, this.tint.a);
                context.setLights(this.environment.light0(), this.environment.light1());
                context.setFog(this.environment.fogEnvironmentalStart(), this.environment.fogEnvironmentalEnd(), this.environment.fogRenderDistanceStart(), this.environment.fogRenderDistanceEnd(), this.environment.fogColor());
                if (this.state.depth().isPresent()) {
                    context.setDepthFunction(this.state.depth().get().depthTest());
                    context.setDepthWrite(this.state.depth().get().writeDepth());
                }
                this.submit.accept(stack, (SubmitNodeCollector)storage);
                children = context.snapshot();
            }
            try (FeatureRenderDispatcher.PreparedFrame frame = BBSNativeDraw.renderer().prepareFrame(storage);
                 RenderPass pass = BBSTransparency.createPass(encoder, () -> "BBS Minecraft geometry", color, depth);){
                if (scissor != null) {
                    pass.enableScissor(scissor.left(), scissor.top(), scissor.width(), scissor.height());
                }
                RenderSystem.bindDefaultUniforms((RenderPass)pass);
                FeatureRenderDispatcher.renderAllFeatures((RenderPass)pass, (FeatureRenderDispatcher.PreparedFrame)frame);
            }
            buffers.endFrame();
        }
        catch (Error | RuntimeException e) {
            BBSNativeDraw.closeRenderer();
            throw e;
        }
        finally {
            this.pickerUniforms.clear();
            this.activeScope = null;
            this.originalTexture = null;
            CURRENT.remove();
            modelView.popMatrix();
            RenderSystem.setProjectionMatrix((GpuBufferSlice)projection, (ProjectionType)projectionType);
            RenderSystem.setShaderFog((GpuBufferSlice)fog);
            RenderSystem.setShaderLights((GpuBufferSlice)lights);
        }
        BBSRenderContext.render(children, encoder, color, depth, scissor);
    }

    private void prepareUniforms(CommandEncoder encoder, Matrix4fc modelView) {
        ByteBuffer projection = encoder.transientMemory().allocateCpu((long)RenderSystem.PROJECTION_MATRIX_UBO_SIZE, 16L);
        ByteBuffer lighting = encoder.transientMemory().allocateCpu((long)Lighting.UBO_SIZE, 16L);
        ByteBuffer fog = encoder.transientMemory().allocateCpu((long)FogRenderer.FOG_UBO_SIZE, 16L);
        projection = Std140Builder.intoBuffer((ByteBuffer)projection).putMat4f(this.environment.projection()).get();
        lighting = Std140Builder.intoBuffer((ByteBuffer)lighting).putVec3((Vector3fc)new Vector3f(this.environment.light0()).mul(this.environment.inverseViewRotation())).putVec3((Vector3fc)new Vector3f(this.environment.light1()).mul(this.environment.inverseViewRotation())).get();
        fog = Std140Builder.intoBuffer((ByteBuffer)fog).putVec4(this.environment.fogColor()).putFloat(this.environment.fogEnvironmentalStart()).putFloat(this.environment.fogEnvironmentalEnd()).putFloat(this.environment.fogRenderDistanceStart()).putFloat(this.environment.fogRenderDistanceEnd()).putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE).get();
        RenderSystem.setProjectionMatrix((GpuBufferSlice)BBSNativeDraw.upload(encoder, projection), (ProjectionType)(this.environment.projection().m33() == 0.0f ? ProjectionType.PERSPECTIVE : ProjectionType.ORTHOGRAPHIC));
        RenderSystem.setShaderLights((GpuBufferSlice)BBSNativeDraw.upload(encoder, lighting));
        RenderSystem.setShaderFog((GpuBufferSlice)BBSNativeDraw.upload(encoder, fog));
        if (this.target >= 0) {
            for (BBSShader shader : BBSNativePicker.all()) {
                shader.getUniform("ModelViewMat").set(modelView);
                shader.getUniform("ProjMat").set(this.environment.projection());
                shader.getUniform("Target").set(this.target);
                this.pickerUniforms.put(shader, shader.snapshot().upload(encoder.transientMemory(), RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment()));
            }
        }
    }

    private void drawLayer(PreparedRenderType type, StagedVertexBuffer.ExecuteInfo info, RenderPass pass, RenderPipeline source) {
        if (this.target >= 0) {
            BBSShader shader = BBSNativePicker.get(source.getVertexFormatBinding(0), this.settings.boneIds());
            BBSShader.DrawState picking = new BBSShader.DrawState(source.getPrimitiveTopology(), this.state.cull() && source.isCull(), Optional.empty(), this.state.depth(), this.state.colorFormat(), this.state.colorMask());
            pass.setPipeline(mchorse.bbs_mod.client.BBSPipelineCache.compiled((RenderPipeline)shader.pipeline(picking, source.getVertexFormatBindings())));
            pass.setUniform("BBSShaderUniforms", this.pickerUniforms.get(shader));
        } else {
            RenderPipeline pipeline = this.pipeline(source);
            if (!BBSTransparency.shouldRender(pipeline)) {
                return;
            }
            pass.setPipeline(mchorse.bbs_mod.client.BBSPipelineCache.compiled((RenderPipeline)BBSTransparency.pipeline(pipeline)));
            RenderSystem.bindDefaultUniforms((RenderPass)pass);
            pass.setUniform("DynamicTransforms", type.dynamicTransforms());
        }
        pass.setVertexBuffer(0, info.vertexBuffer().slice());
        for (PreparedRenderType.Texture texture : type.textures()) {
            if (this.target >= 0 && !texture.name().equals("Sampler0")) continue;
            if (this.settings.texture() != null && texture.name().equals("Sampler0")) {
                if (this.originalTexture == null && this.settings.sourceTexture() == null) {
                    this.originalTexture = texture.textureView();
                }
                if (texture.textureView() == (this.settings.sourceTexture() == null ? this.originalTexture : this.settings.sourceTexture())) {
                    pass.setUniform(texture.name(), this.settings.texture().view(), this.settings.texture().sampler());
                    continue;
                }
            }
            pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        }
        pass.setIndexBuffer(info.indexBuffer(), info.indexType());
        pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
    }

    private RenderPipeline pipeline(RenderPipeline source) {
        boolean cull;
        ColorTargetState original = (ColorTargetState)source.getColorTargetStates().getFirst();
        Optional<BlendFunction> blend = original.blendFunction();
        if (this.tint.a < 1.0f && blend.isEmpty()) {
            blend = Optional.of(BlendFunction.TRANSLUCENT);
        }
        ColorTargetState color = new ColorTargetState(blend, this.state.colorFormat(), original.writeMask() & this.state.colorMask());
        DepthStencilState depth = source.getDepthStencilState();
        if (this.state.depth().isEmpty()) {
            depth = null;
        } else if (depth != null) {
            DepthStencilState requested = this.state.depth().get();
            CompareOp function = requested.depthTest() == CompareOp.GREATER_THAN_OR_EQUAL ? depth.depthTest() : requested.depthTest();
            depth = new DepthStencilState(function, depth.writeDepth() && requested.writeDepth(), depth.depthBiasScaleFactor(), depth.depthBiasConstant());
        }
        boolean bl = cull = this.state.cull() && source.isCull();
        if (color.equals((Object)original) && Objects.equals(depth, source.getDepthStencilState()) && cull == source.isCull()) {
            return source;
        }
        return PIPELINES.computeIfAbsent(new PipelineKey(source, color, depth, cull), key -> new NativePipeline((PipelineKey)key, PIPELINES.size()));
    }

    public static interface Scope
    extends AutoCloseable {
        default public VertexConsumer wrap(VertexConsumer consumer) {
            return consumer;
        }

        @Override
        public void close();
    }

    public record Settings(Supplier<Scope> scope, boolean boneIds, TextureViewAndSampler texture, GpuTextureView sourceTexture) {
        public Settings(Supplier<Scope> scope, boolean boneIds, TextureViewAndSampler texture) {
            this(scope, boneIds, texture, null);
        }
    }

    public record Environment(Matrix4fc projection, Matrix4fc modelView, Vector3fc light0, Vector3fc light1, Vector4fc fogColor, float fogEnvironmentalStart, float fogEnvironmentalEnd, float fogRenderDistanceStart, float fogRenderDistanceEnd, Matrix3fc inverseViewRotation) {
        public Environment(Matrix4fc projection, Matrix4fc modelView, Vector3fc light0, Vector3fc light1, Vector4fc fogColor, float fogEnvironmentalStart, float fogEnvironmentalEnd, float fogRenderDistanceStart, float fogRenderDistanceEnd) {
            this(projection, modelView, light0, light1, fogColor, fogEnvironmentalStart, fogEnvironmentalEnd, fogRenderDistanceStart, fogRenderDistanceEnd, (Matrix3fc)new Matrix3f());
        }

        public Environment {
            projection = new Matrix4f(projection);
            modelView = new Matrix4f(modelView);
            light0 = new Vector3f(light0);
            light1 = new Vector3f(light1);
            fogColor = new Vector4f(fogColor);
            inverseViewRotation = new Matrix3f(inverseViewRotation);
        }
    }

    private record PipelineKey(RenderPipeline source, ColorTargetState color, DepthStencilState depth, boolean cull) {
    }

    private static final class NativePipeline
    extends RenderPipeline {
        private NativePipeline(PipelineKey key, int index) {
            super(Identifier.fromNamespaceAndPath((String)"bbs", (String)("pipeline/native/" + index)), key.source().getShaders(), key.source().getShaderDefines(), (Collection)key.source().getBindGroupLayouts(), new ColorTargetState[]{key.color()}, key.depth(), key.source().getPolygonMode(), key.cull(), (VertexFormat[])key.source().getVertexFormatBindings().toArray(VertexFormat[]::new), key.source().getPrimitiveTopology(), key.source().pushConstantSize(), key.source().getSortKey());
            if (FabricLoader.getInstance().isModLoaded("iris")) {
                IrisUtils.copyPipeline(key.source(), this);
            }
        }
    }
}

