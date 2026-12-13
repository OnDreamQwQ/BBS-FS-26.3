package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.commands.RenderPass;
import mchorse.bbs_mod.graphics.NativeDrawPassLogik;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the engine's own solid pass to BBS without claiming ownership of it.
 *
 * <p>Thin entry points only; the logic lives in
 * {@link mchorse.bbs_mod.graphics.NativeDrawPassLogik}, mirroring the BBS2 tree
 * ({@code mchorse/bbs_mod/mixin/client/NativeDrawPassMixin} +
 * {@code com/afrobama/blendertransform/NativeDrawPassLogik}).</p>
 */
@Mixin(LevelRenderer.class)
public abstract class NativeDrawPassMixin
{
    @Inject(method = "submitFeatures", at = @At("HEAD"))
    private void bbs$beginNativeCapture(CallbackInfo info) throws Throwable
    {
        NativeDrawPassLogik.beginNativeFrame();
    }

    /**
     * Fabric fires {@code AFTER_SOLID_FEATURES} from inside this very method (confirmed with
     * {@code javap} against fabric-rendering-v1 27.3.4), so the scope opened by the logik is still
     * active when BBS submits its models — they borrow the engine's pass instead of opening one.
     */
    @WrapMethod(method = "executeSolid")
    private void bbs$existingSolidPass(ChunkSectionsToRender sections,
        FeatureRenderDispatcher.PreparedFrame prepared, RenderPass pass, Operation<Void> original)
    {
        NativeDrawPassLogik.executeSolid(sections, prepared, pass, original);
    }
}
