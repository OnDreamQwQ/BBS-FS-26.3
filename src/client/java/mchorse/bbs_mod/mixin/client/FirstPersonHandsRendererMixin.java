package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person hand hiding while a playback camera drives the view.
 *
 * <p>1.20 hooked {@code GameRenderer#renderHand(float, PoseStack, boolean)} and cancelled it; 26.3
 * deleted that method and moved the whole first-person pass into
 * {@link FirstPersonHandsAndItemsRenderer}, which {@code GameRenderer} owns as a public field. Its
 * single entry point is {@code submitHandsWithItems}, so cancelling there hides the arm and the held
 * item exactly like the old hook did.</p>
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class FirstPersonHandsRendererMixin
{
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void bbs$hideHands(float tickDelta, PoseStack pose, SubmitNodeCollector collector,
                               PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState handState,
                               CallbackInfo info)
    {
        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController)
        {
            info.cancel();
        }
    }
}
