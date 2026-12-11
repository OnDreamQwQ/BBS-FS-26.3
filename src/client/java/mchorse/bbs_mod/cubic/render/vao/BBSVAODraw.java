package mchorse.bbs_mod.cubic.render.vao;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.DrawPassLease;
import mchorse.bbs_mod.graphics.UiLicht;
import mchorse.bbs_mod.graphics.texture.Texture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.GameRenderer;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.function.Supplier;

/**
 * One VAO model draw, recorded instead of executed.
 *
 * <p>BBS 2.3.1 draws cubic models in the GUI phase by handing the model's vertex array to the
 * picture-in-picture renderer, which replays it inside its own pass. This port cannot do that
 * through {@link ModelVAORenderer} directly: in the GUI phase the shared command encoder is
 * already inside Vanilla's pass, so opening a pass (and uploading the model uniform block)
 * throws — that is what {@code Fremdpass} guards. Recording the draw here moves both actions
 * to the replay, where {@link mchorse.bbs_mod.graphics.gui.BBSGuiRenderer#prepare} owns the
 * encoder and no foreign pass is open.</p>
 *
 * <p>Everything that belongs to the draw is copied at capture time — pipeline, vertex array,
 * model view, normal matrix, tint, light/overlay, pass mode, picking id, emission, texture and
 * skin buffer — because the capture runs mid-frame and the caller's state is gone by replay.
 * Only the GPU resources that must be allocated while no pass is open (the uniform block
 * slice, the dynamic transform slice) are built in {@link #render}, immediately before the
 * pass opens.</p>
 */
public final class BBSVAODraw implements BBSRenderCommand
{
    private final RenderPipeline pipeline;
    private final IModelVAO modelVAO;
    private final Matrix4f modelView;
    private final Matrix3f normalMat;
    private final float r;
    private final float g;
    private final float b;
    private final float a;
    private final int light;
    private final int overlay;
    private final int passMode;
    private final int kennung;
    private final float emission;
    private final Texture texture;
    private final GpuBuffer skin;

    public BBSVAODraw(RenderPipeline pipeline, IModelVAO modelVAO, Matrix4f modelView, Matrix3f normalMat,
        float r, float g, float b, float a, int light, int overlay, int passMode, int kennung,
        float emission, Texture texture, GpuBuffer skin)
    {
        this.pipeline = pipeline;
        this.modelVAO = modelVAO;
        this.modelView = new Matrix4f(modelView);
        this.normalMat = new Matrix3f(normalMat);
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        this.light = light;
        this.overlay = overlay;
        this.passMode = passMode;
        this.kennung = kennung;
        this.emission = emission;
        this.texture = texture;
        this.skin = skin;
    }

    /**
     * Replays the draw into whatever target the picture-in-picture renderer owns.
     *
     * <p>Order matters and mirrors the immediate path in {@link ModelVAORenderer}: the
     * dynamic transform and the model block are written first (both allocate transient
     * memory, which is illegal inside a pass), only then does the pass open.</p>
     */
    @Override
    public void render(CommandEncoder encoder, GpuTextureView color, GpuTextureView depth, ScreenRectangle scissor)
    {
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
            .writeTransform(this.modelView, new Vector4f(this.r, this.g, this.b, this.a));
        GpuBufferSlice block = ModelUniformBlock.upload(this.normalMat, this.light, this.overlay,
            this.passMode, this.kennung, this.emission);

        Supplier<String> name = () -> "bbs-modell";

        try (DrawPassLease lease = DrawPassLease.open(encoder, name, color, depth, null))
        {
            RenderPass pass = lease.pass();

            pass.setPipeline(RenderSystem.getCompiledPipeline(lease.pipeline(this.pipeline)));

            RenderSystem.bindDefaultUniforms(pass);

            /* After bindDefaultUniforms: that call rebinds the global model view, and this
             * draw carries its own. */
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform(ModelVAOPipeline.MODELL_BLOCK, block);

            if (this.skin != null)
            {
                pass.setUniform("SkinMatrices", this.skin);
            }

            GpuBufferSlice lighting = BBSRendering.isRenderingWorld()
                ? RenderSystem.getShaderLights() : UiLicht.scheibe();

            if (lighting != null)
            {
                pass.setUniform("Lighting", lighting);
            }

            if (this.texture != null)
            {
                GameRenderer renderer = Minecraft.getInstance().gameRenderer;
                GpuSampler smooth = RenderSystem.getSamplerCache()
                    .getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);

                pass.setUniform("Sampler0", this.texture.view(), this.texture.sampler());

                /* Sampler1 (overlay) and Sampler2 (light map) are declared by the pipeline; a
                 * bind group missing one of them is incomplete. Same sources as the immediate
                 * path, read by texelFetch and therefore unfiltered. */
                pass.setUniform("Sampler1", mchorse.bbs_mod.forms.renderers.utils.FormUeberlagerung.view(), smooth);
                pass.setUniform("Sampler2", renderer.lightmap(), smooth);
            }

            IrisModelBuffers.draw(this.modelVAO, pass, this.pipeline, this.light, this.overlay);
        }
    }
}
