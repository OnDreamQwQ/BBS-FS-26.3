package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.PreviewProjectionAspect;
import net.minecraft.client.renderer.Projection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Makes the world projection follow the BBS film preview target instead of the window size
 * (see {@link PreviewProjectionAspect}). Vanilla derives the projection from
 * {@code Window.getWidth()/getHeight()} in {@code Camera.update()}; while the film editor is
 * open that does not match the preview target, which stretches/squashes the preview.
 *
 * <p>{@code @ModifyVariable} is used instead of re-calling the methods from an injection so
 * Vanilla's dirty check and matrix computation still run normally and no recursion is
 * introduced. Both entry points are covered because {@code Camera.update()} goes through
 * {@code setupPerspective(zNear, zFar, fov, width, height)}; {@code setSize(width, height)} is
 * the other place where the window dimensions can enter the projection. {@code require = 0}
 * keeps the game starting if a future Minecraft version moves one of these methods -- the
 * preview then simply falls back to the window aspect, as before.</p>
 */
@Mixin(Projection.class)
public abstract class ProjectionMixin
{
    @ModifyVariable(method = "setSize", at = @At("HEAD"), ordinal = 0, argsOnly = true, require = 0)
    private float bbs$previewWidthSetSize(float width)
    {
        return bbs$replace(width, 0F, 0);
    }

    @ModifyVariable(method = "setSize", at = @At("HEAD"), ordinal = 1, argsOnly = true, require = 0)
    private float bbs$previewHeightSetSize(float height)
    {
        return bbs$replace(0F, height, 1);
    }

    @ModifyVariable(method = "setupPerspective", at = @At("HEAD"), ordinal = 3, argsOnly = true, require = 0)
    private float bbs$previewWidthPerspective(float width)
    {
        return bbs$replace(width, 0F, 0);
    }

    @ModifyVariable(method = "setupPerspective", at = @At("HEAD"), ordinal = 4, argsOnly = true, require = 0)
    private float bbs$previewHeightPerspective(float height)
    {
        return bbs$replace(0F, height, 1);
    }

    private static float bbs$replace(float width, float height, int index)
    {
        float[] size = PreviewProjectionAspect.size(width, height);

        return size != null && size.length == 2 ? size[index] : (index == 0 ? width : height);
    }
}
