package mchorse.bbs_mod.client.render.picker;

import java.util.UUID;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import mchorse.bbs_mod.graphics.texture.Texture;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
/**
 * 26.3 port stub.
 *
 * <p>The 1.21.11 implementation drove raw GPU immediate mode (GpuDevice + CommandEncoder +
 * RenderPass + a mapped UBO ring) with an off-screen colour-id target. That entire layer is gone
 * in 26.3, so this port keeps the public surface the rest of the mod calls and degrades picking to
 * a no-op. Restore the colour-id path on top of BufferBuilder/MeshData when the render layer is
 * ported.</p>
 */
public class BBSPickerRenderer
{
    private static int target;
    private static int highlightColor = 0xFFFFFFFF;

    private static Matrix4f projectionOverride;

    private static GpuTextureView targetColor;
    private static GpuTextureView targetDepth;

    private static GpuTextureView sampler0View;
    private static GpuSampler sampler0;

    private BBSPickerRenderer()
    {}

    public static void setProjectionOverride(Matrix4f projection)
    {
        projectionOverride = projection;
    }

    public static Matrix4f getProjectionOverride()
    {
        return projectionOverride;
    }

    public static void setRenderTarget(GpuTextureView color, GpuTextureView depth)
    {
        targetColor = color;
        targetDepth = depth;
    }

    public static void clearRenderTarget()
    {
        targetColor = null;
        targetDepth = null;
    }

    public static GpuTextureView getRenderTargetColor()
    {
        return targetColor;
    }

    public static GpuTextureView getRenderTargetDepth()
    {
        return targetDepth;
    }

    public static void setSampler0(GpuTextureView view, GpuSampler sampler)
    {
        sampler0View = view;
        sampler0 = sampler;
    }

    public static void setSampler0(Texture texture)
    {
        /* 26.3 has no Texture.textureView/sampler fields. A BBS texture reaches the GPU through the
         * AdoptedTexture bridge (that is what Batcher2D already draws with), so resolve the vanilla
         * AbstractTexture it registered and take its view/sampler from there. */
        if (texture == null)
        {
            sampler0View = null;
            sampler0 = null;

            return;
        }

        net.minecraft.client.renderer.texture.AbstractTexture adopted = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(mchorse.bbs_mod.graphics.texture.AdoptedTexture.identifier(texture));

        sampler0View = adopted.getTextureView();
        sampler0 = adopted.getSampler();
    }

    public static void setSampler0(Identifier adopted)
    {
        sampler0View = null;
    }

    public static void setTarget(int target)
    {
        BBSPickerRenderer.target = target;
    }

    public static int getTarget()
    {
        return target;
    }

    public static void setHighlightColor(int highlightColor)
    {
        BBSPickerRenderer.highlightColor = highlightColor;
    }

    public static int getHighlightColor()
    {
        return highlightColor;
    }

    public static UUID getPickedId()
    {
        return null;
    }

    public static GpuBuffer prepareUniform()
    {
        return null;
    }

    public static void draw(RenderPipeline pipeline, MeshData buffer, Matrix4f modelView)
    {
        /* Stub: nothing retains the mesh, so release it (shared Tesselator buffer). */
        if (buffer != null)
        {
            buffer.close();
        }
    }

    public static void drawColorId(RenderPipeline pipeline, MeshData buffer, Matrix4f modelView)
    {
        if (buffer != null)
        {
            buffer.close();
        }
    }

    public static boolean drawHighlight(GpuTextureView source, GpuTextureView target, int w, int h, int index, int highlightColor)
    {
        return false;
    }

    public static boolean drawGeometryHighlight(MeshData buffer, GpuTextureView target, Matrix4f modelView, Matrix4f projection)
    {
        return false;
    }
}
