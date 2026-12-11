package mchorse.bbs_mod.forms;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import mchorse.bbs_mod.graphics.BBSRenderCommand;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.shader.BBSModelCapture;
import mchorse.bbs_mod.graphics.texture.Texture;

import java.util.List;

/**
 * The world counterpart of the GUI preview capture: while {@code LevelRenderer.render} runs, BBS owns
 * one {@link BBSRenderContext}, so form models can be recorded as {@link BBSRenderCommand}s instead of
 * being handed to an engine {@code RenderType} whose mesh has no CPU index table in 26.3 (that missing
 * table is what drops a quad's second triangle).
 *
 * <p>Lifecycle — one context per level pass:
 * <ul>
 *   <li>{@link #begin()} at {@code LevelRenderer.render} HEAD (from {@code QueueDispatch.beginLevelPass}).</li>
 *   <li>{@link #capture} for every solid model a form draws in the world.</li>
 *   <li>{@link #end()} at {@code LevelRenderer.render} RETURN: snapshot, close, replay into the client's
 *       main render target through {@code BBSRenderContext.render}.</li>
 * </ul>
 *
 * <p>Safety: the lane is opt-out ({@code -Dbbs.world.capture=false}), never arms itself for an off-screen
 * target ({@code QueueDispatch.colorOverride/depthOverride}), and disables itself for the rest of the
 * session on the first failure with a single {@code [BBS mesh] world-lane disabled (<reason>)} line.
 * After that every form draw takes the untouched {@code FormTranslucentQueue} path, i.e. exactly the
 * behaviour the build had before this lane existed.
 */
public final class WorldMeshLane
{
    private static final Logger LOGGER = LoggerFactory.getLogger("BBS/world-lane");

    /** Kill switch: {@code -Dbbs.world.capture=false} keeps the engine queue for the whole session. */
    private static final boolean ENABLED = !"false".equalsIgnoreCase(System.getProperty("bbs.world.capture", "true"));

    /**
     * Attempts without a single captured mesh before the lane declares itself useless. An empty world
     * never reaches this (no form draw, no attempt); a world whose every model falls back does.
     */
    private static final int DRY_ATTEMPTS = 200;

    private static BBSRenderContext context;
    private static boolean disabled;
    private static boolean offscreenWarned;
    private static boolean cameraWarned;
    private static boolean staleWarned;
    private static boolean poseWarned;
    private static boolean submitWarned;
    private static String armedPos = "unknown";
    private static int attempts;
    private static int captures;
    private static int frames;

    private WorldMeshLane()
    {}

    /** Arm the frame's context. Called once per level pass, before any form draws. */
    public static void begin()
    {
        if (!ENABLED || disabled)
        {
            return;
        }

        if (context != null)
        {
            /* The previous frame's RETURN never ran (an exception between HEAD and RETURN). The context is
             * still the thread's current one, which would send every later capture into a dead buffer. */
            BBSRenderContext stale = context;

            context = null;

            try
            {
                stale.close();
            }
            catch (Throwable ignored)
            {}

            if (!staleWarned)
            {
                staleWarned = true;
                LOGGER.warn("[BBS mesh] world-lane stale context discarded (previous frame never returned)");
            }
        }

        if (isOffscreen())
        {
            /* A scoped off-screen target owns this pass (framebuffer form, film stencil). Those paths keep
             * the engine queue unchanged on purpose. */
            if (!offscreenWarned)
            {
                offscreenWarned = true;
                LOGGER.info("[BBS mesh] world-lane idle (off-screen target owns the pass); forms use the engine queue");
            }

            return;
        }

        Minecraft mc = Minecraft.getInstance();

        if (mc == null || mc.gameRenderer == null)
        {
            return;
        }

        CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        Matrix4f projection = camera == null ? null : new Matrix4f(camera.projectionMatrix);

        if (projection == null || projection.m00() == 0F)
        {
            if (!cameraWarned)
            {
                cameraWarned = true;
                LOGGER.info("[BBS mesh] world-lane idle (camera render state not ready); forms use the engine queue");
            }

            return;
        }

        try
        {
            Matrix4f view = new Matrix4f(camera.viewRotationMatrix).translate(-(float) camera.pos.x, -(float) camera.pos.y, -(float) camera.pos.z);
            armedPos = String.format("(%.2f, %.2f, %.2f)", camera.pos.x, camera.pos.y, camera.pos.z);
            GpuFormat format = mc.gameRenderer.mainRenderTarget().getColorTexture().getFormat();
            BBSRenderContext armed = new BBSRenderContext(projection, view, format, true);

            armed.setInverseViewRotation(new Matrix3f(view).invert());

            context = armed;
        }
        catch (Throwable t)
        {
            disable("begin: " + describe(t));
        }
    }

    /** The armed context, or null when this draw must take the engine queue. */
    public static BBSRenderContext active()
    {
        if (context == null || disabled || isOffscreen())
        {
            return null;
        }

        if (!BBSRenderContext.isActive() || BBSRenderContext.current() != context)
        {
            return null;
        }

        return context;
    }

    /**
     * Record one world model. Returns false when the lane could not record it (it just disabled itself),
     * in which case the caller must keep its mesh and use the engine queue.
     */
    public static boolean capture(MeshData mesh, Texture texture)
    {
        BBSRenderContext armed = active();

        if (armed == null)
        {
            return false;
        }

        /* submitCustomGeometry(MeshData, RenderType) carries a mesh and a layer, but no pose: the cubic
         * and BOBJ builders bake the pose into the vertices (ModelVAO#writeImmediate), so the mesh is
         * already in world space. The model-view this lane arms must therefore be the camera's full
         * world->view transform (rotation * translation), not viewRotationMatrix alone and certainly not
         * identity: with identity the geometry is projected straight from world coordinates, which is
         * the "flat overlapping slices / camera not where it should be" artefact in the 2026-12-11
         * report. CameraRenderState carries pos and viewRotationMatrix, so the transform is exact. */
        if (!poseWarned)
        {
            poseWarned = true;
            LOGGER.info("[BBS mesh] world view=rotation*translation pos={}", armedPos);
        }

        attempts++;

        try
        {
            BBSModelCapture.capture(armed, mesh, texture);
            captures++;

            return true;
        }
        catch (Throwable t)
        {
            disable("capture: " + describe(t));

            return false;
        }
    }

    /** Close the frame's context and replay what it recorded. Called at {@code LevelRenderer.render} RETURN. */
    public static void end()
    {
        frames++;

        BBSRenderContext armed = context;

        context = null;

        if (armed == null)
        {
            return;
        }

        List<BBSRenderCommand> meshes = List.of();

        try
        {
            /* snapshot() copies the command list; close() then clears the context's own list, so the copy
             * has to be taken first. */
            meshes = armed.snapshot();
        }
        catch (Throwable t)
        {
            disable("snapshot: " + describe(t));
        }

        try
        {
            armed.close();
        }
        catch (Throwable t)
        {
            disable("close: " + describe(t));
        }

        if (meshes.isEmpty())
        {
            watchdog();

            return;
        }

        try
        {
            Minecraft mc = Minecraft.getInstance();
            GpuTextureView color = mc.gameRenderer.mainRenderTarget().getColorTextureView();
            GpuTextureView depth = mc.gameRenderer.mainRenderTarget().getDepthTextureView();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

            try
            {
                BBSRenderContext.render(meshes, encoder, color, depth);
            }
            finally
            {
                /* A CommandEncoder is not AutoCloseable in 26.3: submit() is the only release path, and
                 * an encoder that is never submitted keeps the front-end surface acquired. That leak is
                 * what made Minecraft.close() throw "Cannot close a surface while it is acquired"
                 * (crash-2026-12-11_18.04.36-client.txt). */
                submit(encoder);
            }

            if (frames <= 3 || frames % 600 == 0)
            {
                LOGGER.info("[BBS mesh] world-lane drew {} mesh(es) (frame {}, attempts {}, captures {})",
                    meshes.size(), frames, attempts, captures);
            }
        }
        catch (Throwable t)
        {
            disable("render: " + describe(t));
        }

        watchdog();
    }

    /** One release path for our own encoders; a failure is reported once and never retried per frame. */
    public static void submit(CommandEncoder encoder)
    {
        try
        {
            encoder.submit();
        }
        catch (Throwable t)
        {
            if (!submitWarned)
            {
                submitWarned = true;
                LOGGER.warn("[BBS mesh] encoder submit failed: {}", describe(t));
            }
        }
    }

    /**
     * Releases everything this lane still owns at shutdown. Called from {@code Minecraft.close} HEAD:
     * at that point the device is about to be destroyed, so a still-armed context (and any encoder it
     * holds) has to be dropped instead of left for the next frame.
     */
    public static void shutdown()
    {
        BBSRenderContext armed = context;

        context = null;

        if (armed != null)
        {
            try
            {
                armed.close();
            }
            catch (Throwable t)
            {
                LOGGER.warn("[BBS mesh] shutdown cleanup failed to close the world context: {}", describe(t));
            }
        }

        LOGGER.info("[BBS mesh] shutdown cleanup (world lane, frames {}, captures {})", frames, captures);
    }

    /** True when a scoped off-screen target owns the pass; those paths keep the engine queue verbatim. */
    private static boolean isOffscreen()
    {
        return QueueDispatch.colorOverride != null || QueueDispatch.depthOverride != null;
    }

    private static void watchdog()
    {
        if (!disabled && attempts >= DRY_ATTEMPTS && captures == 0)
        {
            disable("no mesh captured after " + attempts + " attempts");
        }
    }

    private static void disable(String reason)
    {
        if (disabled)
        {
            return;
        }

        disabled = true;
        LOGGER.warn("[BBS mesh] world-lane disabled ({}); forms fall back to the engine queue from now on", reason);
    }

    private static String describe(Throwable t)
    {
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
