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

            /* The preview owns its own orbit camera inside its off-screen target, and that camera is ABSOLUTELY
             * positioned (setupPosition(): position.set(renderer.pos) + the orbit offset) - while its distance keeps
             * animating toward the panel's target. Adding any of that to the world camera either teleported the view
             * out by the player's world coordinates or made the zoom drift at the speed of the panel's smoothing.
             * The editor only wants the player's eyes plus body yaw here; the orbit belongs to the preview. */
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