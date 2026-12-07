package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.particles.vanilla.VanillaParticleScene;
import net.minecraft.client.particle.Particle;
import mchorse.bbs_mod.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A particle reads its light out of the world it lives in. The editor's preview
 * scene is parked above the build limit so nothing collides with it, and in the
 * Nether or the End there is no sky light up there &mdash; the particles would
 * come out black. Everything else in the preview is drawn at full light
 * anyway (see UIFormRenderer), so particles match it while the scene is drawing.
 *
 * <p>26.3 removed {@code getBrightness} and kept the packed-light accessor
 * {@code getLightCoords(float)}; that is the same number the old method fed into
 * the vertex builder, so the override moves there. The return is an {@code int}
 * light value, hence {@link CallbackInfoReturnable} and an explicit
 * {@code setReturnValue} -- without it the packed light would come back 0 and every
 * preview particle would render pitch black.</p>
 */
@Mixin(Particle.class)
public class ParticleMixin
{
    @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true)
    private void bbs$fullBrightInPreview(float partialTick, CallbackInfoReturnable<Integer> cir)
    {
        if (VanillaParticleScene.isRendering())
        {
            cir.setReturnValue(LightTexture.FULL_BRIGHT);
        }
    }
}
