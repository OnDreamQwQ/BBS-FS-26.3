package mchorse.bbs_mod.ui.morphing.camera;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Supplier;

public class ImmersiveMorphingCameraController implements ICameraController
{
    private Supplier<UIModelRenderer> modelRenderer;

    public ImmersiveMorphingCameraController(Supplier<UIModelRenderer> modelRenderer)
    {
        this.modelRenderer = modelRenderer;
    }

    @Override
    public void setup(Camera camera, float transition)
    {
        UIModelRenderer renderer = this.modelRenderer.get();
        LocalPlayer player = Minecraft.getInstance().player;

        float yBodyRot = MathUtils.toRad(Lerps.lerp(player.yBodyRotO, player.yBodyRot, transition));

        camera.position.lerp(new Vector3d(player.position().x, player.position().y, player.position().z), transition);
        camera.rotation.set(0, yBodyRot, 0);

        if (renderer == null)
        {
            Vector3f rotation = Matrices.rotation(0F, -yBodyRot);

            rotation.mul(2F);
            camera.position.add(rotation.x, rotation.y + 1F, rotation.z);
            camera.setFov(Minecraft.getInstance().options.fov().get());
        }
        else
        {
            renderer.setupPosition();

            Camera rendererCamera = renderer.camera;

            /* The renderer camera is positioned ABSOLUTELY (setupPosition() does position.set(renderer.pos) plus the
             * orbit offset), so adding it to the player position teleported the camera out by whatever world
             * coordinates the player stood at - near spawn it looked right, further out it drifted away frame after
             * frame (the lerp only partially pulled it back). Only the orbit offset belongs here. */
            Vector3f offset = new Vector3f(
                (float) (rendererCamera.position.x - renderer.pos.x),
                (float) (rendererCamera.position.y - renderer.pos.y),
                (float) (rendererCamera.position.z - renderer.pos.z)
            );

            Vector3f rotate = Matrices.rotate(offset, 0F, -yBodyRot);

            camera.position.add(rotate);
            camera.rotation.add(rendererCamera.rotation);
            camera.fov = rendererCamera.fov;
        }
    }

    @Override
    public int getPriority()
    {
        return 100500;
    }

    @Override
    public void update()
    {}
}