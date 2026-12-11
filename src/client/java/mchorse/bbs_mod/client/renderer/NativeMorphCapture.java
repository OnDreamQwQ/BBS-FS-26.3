package mchorse.bbs_mod.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.cubic.render.vao.IModelVAO;
import mchorse.bbs_mod.forms.FormSammler;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.GpuBackend;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import org.joml.Matrix4f;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Captures a morph's native body while retaining its original collector and late bodyparts. */
public final class NativeMorphCapture
{
    public static final class CapturedBody
    {
        private final Form form;
        private final IEntity entity;
        private final Set<IModelVAO> vaos = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<ParticleKey> particles = new HashSet<>();
        private final int generation = resetGeneration;

        private CapturedBody(Form form, IEntity entity)
        {
            this.form = form;
            this.entity = entity;
        }
    }

    private static CapturedBody capturing;
    private static CapturedBody replaying;
    private static int resetGeneration;
    private static boolean accepting;
    private static ParticleKey particle;
    private static boolean verweigertGewarnt;
    private static final Map<Actor, CapturedBody> ORIGINAL = new HashMap<>();
    private record Actor(Form form, IEntity entity)
    {
        @Override public boolean equals(Object value)
        { return value instanceof Actor actor && this.form == actor.form && this.entity == actor.entity; }
        @Override public int hashCode()
        { return System.identityHashCode(this.form) * 31 + System.identityHashCode(this.entity); }
    }
    private record ParticleKey(Actor actor, Matrix4f pose) {}

    private NativeMorphCapture()
    {}

    /**
     * Capture bookkeeping going out of step only costs the capture itself, never the frame that
     * was drawing the particles. Warn once; the per-particle paths above degrade instead.
     */
    private static void verweigert(String grund)
    {
        if (verweigertGewarnt)
        {
            return;
        }

        verweigertGewarnt = true;
        System.err.println("[BBS] " + grund + "; the particle is drawn without being captured");
    }

    public static CapturedBody capture(Form form, IEntity entity, PoseStack stack,
        int light, int overlay, float transition)
    {
        /* BBS2 handed the body to vitrail here so its native frame could collect and replay it.
         * Vitrail is not bundled (see docs/BBS2-RENDER-PORT.md), so there is nothing to hand it
         * to: no body is captured and every form renders through the ordinary path. */
        return null;
    }

    /** The original collector still renders every equipment/bodypart exactly where it did. */
    public static void original(Form form, FormRenderingContext context, Runnable render)
    {
        render.run();
    }

    public static void original(Form form, IEntity entity, Runnable render)
    {
        render.run();
    }

    public static boolean capturingParticles()
    {
        return accepting && capturing != null;
    }

    public static boolean suppressesParticle(Form form, IEntity entity, Matrix4f pose)
    {
        ParticleKey key = new ParticleKey(new Actor(form, entity), new Matrix4f(pose));
        return capturing != null && capturing.particles.contains(key)
            || replaying != null && replaying.particles.contains(key);
    }

    public static void particle(Form form, IEntity entity, Matrix4f pose, Runnable render)
    {
        if (!capturingParticles())
        {
            /* No morph frame owns this particle: draw it normally instead of failing the frame. */
            verweigert("Particle capture has no owning morph frame");

            render.run();

            return;
        }
        ParticleKey previous = particle;
        int generation = resetGeneration;
        particle = new ParticleKey(new Actor(form, entity), new Matrix4f(pose));
        try { render.run(); }
        finally { particle = generation == resetGeneration ? previous : null; }
    }

    /** Transfer a real owned mesh; the native actor frame releases it on drain or abort. */
    /**
     * The queue's own mesh-bearing command (BBS2's {@code NetzBefehl}) is {@link FormTranslucentQueue.BufferCommand}
     * in this tree; the handle is only an ownership token, the actor frame records the key.
     */
    public static boolean retainParticle(FormTranslucentQueue.BufferCommand mesh)
    {
        if (particle == null) return false;
        if (!capturingParticles())
        {
            /* The frame that owned this particle already closed; dropping the transfer only
             * means this particle is not captured, not that the frame has to die. */
            verweigert("Particle capture frame expired before transfer");

            return false;
        }
        capturing.particles.add(particle);
        return true;
    }

    public static void captured(IModelVAO vao)
    {
        if (capturing != null) capturing.vaos.add(vao);
    }

    public static boolean replayingBody(Form form, IEntity entity)
    {
        return replaying != null && replaying.form == form && replaying.entity == entity;
    }

    public static boolean suppresses(IModelVAO vao)
    {
        return replaying != null && replaying.form == FormUtilsClient.getCurrentForm()
            && replaying.vaos.contains(vao);
    }

    public static boolean suppresses(com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline,
        IModelVAO vao, Matrix4f pose, float r, float g, float b, float a, int light, int overlay,
        int pass, mchorse.bbs_mod.graphics.texture.Texture texture, float emission)
    {
        return suppresses(vao);
    }

    public static void replay(CapturedBody body, Runnable render)
    {
        CapturedBody previous = replaying;
        int generation = resetGeneration;
        replaying = body != null && body.generation == resetGeneration ? body : null;
        try
        {
            render.run();
        }
        finally
        {
            replaying = generation == resetGeneration ? previous : null;
        }
    }

    public static void reset()
    {
        resetGeneration++;
        accepting = false;
        capturing = null;
        replaying = null;
        particle = null;
        ORIGINAL.clear();
    }

    public static void beginCollection()
    {
        accepting = true;
    }

    public static void endCollection()
    {
        accepting = false;
    }
}
