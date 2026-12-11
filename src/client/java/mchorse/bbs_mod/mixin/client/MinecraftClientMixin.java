package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.structure.StructureWand;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The structure wand takes the mouse buttons here, before the game decides what a click means:
 * this is the one place a click passes through whether it lands on a block, an entity or the air,
 * and the wand must act the same on all three.
 *
 * 26.3 renamed both entry points and changed one of them:
 * <ul>
 *   <li>{@code doAttack()} -> {@code startAttack()}, and void became {@code boolean}. A boolean
 *       target needs {@link CallbackInfoReturnable}; cancelling without an explicit
 *       {@code setReturnValue} would let the vanilla method return its default {@code false},
 *       which reads in game as "the click did nothing at all" rather than as "the wand handled
 *       it" -- the silent failure mode, not a crash.</li>
 *   <li>{@code doItemUse()} -> {@code startUseItem()}, still void, so {@code ci.cancel()} stays
 *       correct.</li>
 * </ul>
 */
@Mixin(Minecraft.class)
public class MinecraftClientMixin
{
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    public void wandAttack(CallbackInfoReturnable<Boolean> cir)
    {
        if (StructureWand.onAttack())
        {
            /* false = this click was consumed by the wand; do not let vanilla start an attack. */
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    public void wandUse(CallbackInfo ci)
    {
        if (StructureWand.onUse())
        {
            ci.cancel();
        }
    }
    /**
     * Releases what the mesh lanes still own before the device goes away. 26.3 throws
     * "Cannot close a surface while it is acquired" from FrontendGpuSurface.close when an encoder
     * was never submitted, and that exception aborts Minecraft.close (crash 2026-12-11_18.04.36).
     */
    @Inject(method = "close", at = @At("HEAD"))
    public void bbs$shutdownCleanup(CallbackInfo ci)
    {
        try
        {
            mchorse.bbs_mod.forms.WorldMeshLane.shutdown();
        }
        catch (Throwable t)
        {
            org.slf4j.LoggerFactory.getLogger("BBS/shutdown").warn("[BBS mesh] shutdown cleanup failed", t);
        }
    }
}
