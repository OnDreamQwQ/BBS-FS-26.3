package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * {@code Particle#buildGeometry} takes a vanilla camera and nothing else &mdash; it
 * subtracts the camera position from the particle's position and billboards by its
 * rotation. To draw particles inside a UI viewport we hand it a stand-in camera placed
 * where the preview camera stands, which means writing pos/rotation from the outside.
 *
 * <p>26.3 renamed the position setter {@code setPos -> setPosition} (three doubles, still
 * {@code protected}); {@code setRotation} kept its name. An invoker rather than an access
 * widener on purpose: {@link CameraMixin} shadows both as {@code protected}, and widening
 * them to public would make that shadow illegal.</p>
 */
@Mixin(Camera.class)
public interface CameraInvoker
{
    @Invoker("setPosition")
    public void bbs$setPos(double x, double y, double z);

    @Invoker("setRotation")
    public void bbs$setRotation(float yaw, float pitch);
}
