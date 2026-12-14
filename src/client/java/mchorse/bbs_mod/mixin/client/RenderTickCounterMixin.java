package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Frame rhythm while recording a video — port of the reference's AufnahmeBildtaktLogik.
 *
 * <p>Without it the recording pump was dead: {@code BBSRendering.canRender} is only ever set here
 * (the engine's own advanceGameTime knows nothing about the recorder), so the END_MAIN handler that
 * calls {@code VideoRecorder.recordFrame()} never fired and the export wrote zero frames — ffmpeg
 * reported "Output file is empty, nothing was encoded" once the film had played to its end.</p>
 *
 * <p>Each recorded frame advances the game time by exactly {@code 20 / videoFrameRate} ticks and
 * forces the tick count owed to the integrated server into {@code VideoRecorder.serverTicks}
 * (IntegratedServerMixin then runs the server ticks the recorded frame needs); the optional frame
 * limiter decides whether this frame is rendered at all via {@code canRender}.</p>
 */
@Mixin(DeltaTracker.Timer.class)
public class RenderTickCounterMixin
{
    @Shadow
    private float deltaTickResidual;

    @Shadow
    private float deltaTicks;

    @Shadow
    private long lastMs;

    private int bbs$heldFrames;
    private long bbs$lastFrameTime;

    @Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
    public void bbs$recordingFrameRhythm(long timeMs, CallbackInfoReturnable<Integer> info)
    {
        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder == null || !recorder.isRecording())
        {
            /* Not recording: the held counter must not leak into the next take. */
            this.bbs$heldFrames = 0;

            return;
        }

        if (recorder.getCounter() == 0)
        {
            this.deltaTickResidual = 0F;
        }

        if (this.bbs$heldFrames != 0)
        {
            BBSRendering.canRender = false;

            this.bbs$heldFrames = this.bbs$weiterZaehlen(this.bbs$heldFrames);
            info.setReturnValue(0);

            return;
        }

        if (BBSSettings.videoLimitFrameRate.get())
        {
            long gap = (long) (1000F / BBSRendering.getVideoFrameRate());

            if (timeMs - this.bbs$lastFrameTime < gap)
            {
                BBSRendering.canRender = false;
                info.setReturnValue(0);

                return;
            }

            this.bbs$lastFrameTime = timeMs;
        }

        /* The first frame of a take only counts the frame, the tick budget starts with the second. */
        float ticks = recorder.getCounter() == 0 ? 0F : 20F / (float) BBSRendering.getVideoFrameRate();

        this.deltaTickResidual += ticks;

        int whole = (int) this.deltaTickResidual;

        this.deltaTickResidual -= whole;
        recorder.serverTicks += whole;
        BBSRendering.canRender = true;

        this.deltaTicks = ticks;
        this.lastMs = timeMs;
        this.bbs$heldFrames = this.bbs$weiterZaehlen(0);
        info.setReturnValue(whole);
    }

    private int bbs$weiterZaehlen(int held)
    {
        int next = held + 1;

        return next >= BBSSettings.videoHeldFrames.get() ? 0 : next;
    }
}
