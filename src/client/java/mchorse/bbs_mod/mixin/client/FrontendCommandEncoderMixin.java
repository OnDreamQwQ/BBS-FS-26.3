package mchorse.bbs_mod.mixin.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import java.util.List;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.graphics.NativeDrawPassScope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Registers the pass the engine opens for itself while the level renders, so
 * {@link mchorse.bbs_mod.graphics.DrawPassLease#open} can borrow it instead of creating a second
 * pass (26.3 refuses that with "Close the existing render pass before creating a new one!").
 *
 * <p>Only passes created during {@code LevelRenderer.render} are registered; BBS' own passes are
 * created outside that window, and registering them would make the next borrow match itself.</p>
 */
@Mixin(FrontendCommandEncoder.class)
public class FrontendCommandEncoderMixin
{
    @Inject(method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
        at = @At("RETURN"))
    public void bbs$merkeFremdpass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> info)
    {
        if (!QueueDispatch.levelPassOpen())
        {
            return;
        }

        RenderPass pass = info.getReturnValue();
        List<RenderPassDescriptor.Attachment<java.util.Optional<org.joml.Vector4fc>>> farben = descriptor.colorAttachments();

        if (pass == null || farben == null || farben.isEmpty())
        {
            return;
        }

        GpuTextureView farbe = farben.get(0).textureView();
        RenderPassDescriptor.Attachment<java.util.OptionalDouble> tiefe = descriptor.depthAttachment();

        NativeDrawPassScope.merken(pass, farbe, tiefe == null ? null : tiefe.textureView(), "engine");
    }
}
