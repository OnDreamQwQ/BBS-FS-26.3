package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BooleanSupplier;

@Mixin(IntegratedServer.class)
public class IntegratedServerMixin
{
    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
    private void onTick(IntegratedServer server, BooleanSupplier supplier, Operation<Void> original)
    {
        /* Once the levels are gone the server is on its way out, and `MinecraftServer.tickServer` walks
         * `tickChildren` -> `ServerClockManager.tick` -> `overworld()`, which NPEs on a server without levels
         * and takes the whole server thread with it ("Encountered an unexpected exception"). Verified in the
         * 2026-12-09 20:56:50 log: three dimensions saved at :43, "Time elapsed: 1845 ms", and the very next
         * tick after that threw at MinecraftServer.overworld(MinecraftServer.java:1185). Skipping the tick is
         * the right answer - there is nothing left to tick. */
        if (!server.getAllLevels().iterator().hasNext())
        {
            return;
        }

        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        if (videoRecorder.isRecording())
        {
            while (videoRecorder.lastServerTicks < videoRecorder.serverTicks)
            {
                original.call(server, supplier);

                videoRecorder.lastServerTicks += 1;
            }
        }
        else
        {
            original.call(server, supplier);
        }
    }
}