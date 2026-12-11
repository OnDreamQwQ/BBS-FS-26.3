package mchorse.bbs_mod.graphics.shader;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.slf4j.Logger;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.logging.LogUtils;

import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.graphics.BBSRenderContext;
import mchorse.bbs_mod.graphics.texture.Texture;

/**
 * Records one self-held model mesh (preview and world) into the active {@link BBSRenderContext}.
 *
 * <p>26.3 keeps no CPU index table for a QUADS mesh — {@code MeshData#indexBuffer()} is null, proven by
 * the {@code "[BBS geo] path=indexed idx=[]"} dump — so replaying a mesh through the engine collector
 * cannot rebuild the quad corners and silently drops the last triangle. {@link BBSGeometry} does build
 * the table itself, so the mesh is recorded here and replayed by {@code BBSGuiRenderer} (preview) or
 * {@code BBSRenderCommand} (world) instead.</p>
 *
 * <p>Every outcome is logged once so a single run tells the whole story: {@code captured} carries the
 * vertex/index counts, {@code capture-fallback} names the reason the textured path was skipped and
 * shows that the mesh was still recorded in vertex colours rather than dropped.</p>
 */
public final class BBSModelCapture
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Matrix3f IDENTITY_NORMAL = new Matrix3f();

    /** Successful captures are logged this many times, fallbacks once per distinct reason. */
    private static final int CAPTURE_LOG = 4;
    private static final Set<String> SAID = ConcurrentHashMap.newKeySet();
    private static int captures;

    private BBSModelCapture()
    {}

    /**
     * @param texture the texture the form bound for this draw, or null when nothing is bound; the
     *                capture then falls back to vertex colours.
     * @return true when the mesh was recorded with the texture shader, false for the colour fallback.
     */
    public static boolean capture(BBSRenderContext context, MeshData mesh, Texture texture)
    {
        BBSGeometry source = new BBSGeometry(mesh, false);
        BBSGeometry converted = null;
        String reason = texture == null ? "no bound texture" : BBSModelGeometry.unsupportedReason(source);

        if (reason == null)
        {
            try
            {
                converted = BBSModelGeometry.toModelTexture(source);
            }
            catch (RuntimeException e)
            {
                reason = "conversion failed: " + e.getMessage();
            }
        }

        if (converted != null)
        {
            try
            {
                context.setTexture(0, texture);
                context.capture(converted, BBSShaders.getModelTexture(), IDENTITY, IDENTITY_NORMAL);
                logCaptured(converted);

                return true;
            }
            finally
            {
                converted.close();
                source.close();
            }
        }

        /* Never a blank frame: an unsupported layout still records the original mesh in vertex colours. */
        context.capture(source, BBSShaders.getColor(), IDENTITY, IDENTITY_NORMAL);

        String key = reason == null ? "unknown" : reason;

        if (SAID.size() < 8 && SAID.add(key))
        {
            MeshData.DrawState state = source.getState();

            LOGGER.info("[BBS mesh] capture-fallback ({}) fmt=color verts={} idx={} ({})",
                key, state.vertexCount(), state.indexCount(), BBSModelGeometry.describe(source.getState().format()));
        }

        source.close();

        return false;
    }

    private static void logCaptured(BBSGeometry geometry)
    {
        if (captures >= CAPTURE_LOG)
        {
            return;
        }

        captures++;

        MeshData.DrawState state = geometry.getState();

        LOGGER.info("[BBS mesh] captured fmt=pos_tex_color verts={} idx={}",
            state.vertexCount(), state.indexCount());
    }
}