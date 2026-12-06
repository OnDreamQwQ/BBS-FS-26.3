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

        /* TODO(26.3): float yBodyRot = MathUtils.toRad(Lerps.lerp(player.lastBodyYaw, player.yBodyRot, transition)); */

        /* TODO(26.3): camera.position.set(player.lastX, player.lastY, player.lastZ); */
        camera.position.lerp(new Vector3d(player.position().x, player.position().y, player.position().z), transition);
        /* TODO(26.3): camera.rotation.set(0, yBodyRot, 0); */

        if (renderer == null)
        {
            /* TODO(26.3): Vector3f rotation = Matrices.rotation(0F, -yBodyRot); */

            rotation.mul(2F);
            camera.position.add(rotation.x, rotation.y + 1F, rotation.z);
            /* TODO(26.3): camera.setFov(Minecraft.getInstance().options.getFov().getValue()); */
        }
        else
        {
            renderer.setupPosition();

            Camera rendererCamera = renderer.camera;

            /* TODO(26.3): Vector3f rotate = Matrices.rotate(new Vector3f().set(rendererCamera.position), 0F, -yBodyRot); */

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