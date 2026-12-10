/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4fc;

public final class BBSScene {
    public static final BBSScene EMPTY = new BBSScene(List.of(), (Matrix4fc)new Matrix4f(), (Matrix4fc)new Matrix4f());
    private final List<BBSRenderCommand> commands;
    private final Matrix4f inverseProjection;
    private final Matrix4f inverseView;

    public static BBSScene capture(Consumer<PoseStack> extract) {
        CameraRenderState camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        return BBSScene.capture(camera.pos.x, camera.pos.y, camera.pos.z, extract);
    }

    public static BBSScene capture(double x, double y, double z, Consumer<PoseStack> extract) {
        Minecraft minecraft = Minecraft.getInstance();
        CameraRenderState camera = minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        Matrix4f projection = new Matrix4f((Matrix4fc)camera.projectionMatrix);
        Matrix4f view = new Matrix4f((Matrix4fc)camera.viewRotationMatrix);
        GpuFormat format = minecraft.gameRenderer.mainRenderTarget().getColorTexture().getFormat();
        PoseStack stack = new PoseStack();
        stack.mulPose((Matrix4fc)view);
        stack.translate(x - camera.pos.x, y - camera.pos.y, z - camera.pos.z);
        Matrix4f origin = new Matrix4f((Matrix4fc)stack.last().pose());
        try (BBSRenderContext context = new BBSRenderContext((Matrix4fc)projection, (Matrix4fc)new Matrix4f(), format, true);){
            FogData fog = camera.fogData;
            context.setInverseViewRotation((Matrix3fc)new Matrix3f((Matrix4fc)view).invert());
            context.setLights((Vector3fc)new Vector3f(0.2f, 1.0f, -0.7f).normalize().mulDirection((Matrix4fc)view), (Vector3fc)new Vector3f(-0.2f, 1.0f, 0.7f).normalize().mulDirection((Matrix4fc)view));
            context.setFog(fog.environmentalStart, fog.environmentalEnd, fog.renderDistanceStart, fog.renderDistanceEnd, (Vector4fc)fog.color);
            extract.accept(stack);
            BBSScene bBSScene = new BBSScene(context.snapshot(), (Matrix4fc)projection, (Matrix4fc)origin);
            return bBSScene;
        }
    }

    public BBSScene(List<BBSRenderCommand> commands, Matrix4fc projection, Matrix4fc view) {
        this.commands = List.copyOf(commands);
        this.inverseProjection = new Matrix4f(projection).invert();
        this.inverseView = new Matrix4f(view).invert();
    }

    public List<BBSRenderCommand> place(Matrix4fc projection, Matrix4fc modelView) {
        Matrix4f projectionTransform = new Matrix4f(projection).mul((Matrix4fc)this.inverseProjection);
        Matrix4f modelViewTransform = new Matrix4f(modelView).mul((Matrix4fc)this.inverseView);
        ArrayList<BBSRenderCommand> commands = new ArrayList<BBSRenderCommand>(this.commands.size());
        for (BBSRenderCommand command : this.commands) {
            commands.add(command.transform((Matrix4fc)projectionTransform, (Matrix4fc)modelViewTransform));
        }
        return List.copyOf(commands);
    }

    public boolean isEmpty() {
        return this.commands.isEmpty();
    }
}

