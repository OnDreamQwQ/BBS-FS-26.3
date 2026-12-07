package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.CameraController;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 reshaped {@link Camera}: {@code update} now takes a {@link DeltaTracker} (the level,
 * the focused entity and the two booleans moved into the tracker/render state), and the
 * position setter was renamed {@code setPos -> setPosition}. The rotation setter survived.
 *
 * <p>The injection used to leave the rotation out because the controller's accessors were
 * mid-port; with {@code getYaw()}/{@code getPitch()} back, both halves are written again --
 * a camera placed but not rotated frames the shot from the world's default orientation.</p>
 */
@Mixin(Camera.class)
public abstract class CameraMixin
{
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "update", at = @At(value = "RETURN"))
    public void onUpdate(DeltaTracker deltaTracker, CallbackInfo ci)
    {
        CameraController controller = BBSModClient.getCameraController();

        controller.setup(controller.camera, deltaTracker.getGameTimeDeltaPartialTick(false));

        if (controller.getCurrent() != null)
        {
            Vector3d position = controller.getPosition();

            this.setPosition(position.x, position.y, position.z);
            this.setRotation(controller.getYaw(), controller.getPitch());
        }
    }
}
