package mchorse.bbs_mod.particles.vanilla;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.mixin.client.CameraInvoker;
import mchorse.bbs_mod.mixin.client.ParticleManagerInvoker;
import mchorse.bbs_mod.utils.MathUtils;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.Camera;
import mchorse.bbs_mod.graphics.RenderTypeFactory;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.particles.ParticleOptions;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.WeakHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * A pocket of vanilla particles that lives inside a UI viewport.
 *
 * <p>Vanilla's own {@link net.minecraft.client.particle.ParticleManager} cannot
 * be used for this: everything handed to it is drawn by the world pass, so a
 * preview would spray particles into the game behind the interface instead of
 * into the panel. What this class borrows is only the factory &mdash; the
 * particle is created through {@link ParticleManagerInvoker}, then owned,
 * ticked and drawn here.
 *
 * <p>A particle still reads the world for collisions and physics, so the scene
 * is anchored above the build limit ({@link #ORIGIN_HEIGHT}), where the chunk is
 * loaded but no block can get in the way. Light is forced to full by
 * {@code ParticleMixin} while {@link #render} runs, matching the rest of the
 * preview.
 */
public class VanillaParticleScene
{
    /** How far above the world's ceiling the scene is parked. */
    private static final int ORIGIN_HEIGHT = 32;

    /** A runaway emitter (count 100 at frequency 1) must not eat the client. */
    private static final int MAX_PARTICLES = 4096;

    private static boolean rendering;

    private final List<Particle> particles = new ArrayList<>();
    private final Camera camera = new Camera();
    private final Vector3d origin = new Vector3d();

    /**
     * Whether a preview scene is drawing right now &mdash; the one thing the
     * particles themselves need to know, since their light comes from a world
     * they are only nominally in.
     */
    public static boolean isRendering()
    {
        return rendering;
    }

    public void clear()
    {
        this.particles.clear();
    }

    /**
     * Spawn a particle at a point given in the preview's own space.
     */
    public void spawn(ParticleOptions effect, double x, double y, double z, double velocityX, double velocityY, double velocityZ)
    {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel world = mc.level;

        if (world == null || this.particles.size() >= MAX_PARTICLES)
        {
            return;
        }

        /* Re-anchoring while particles are alive would leave them behind the
         * camera, so the origin only follows the player between bursts */
        if (this.particles.isEmpty())
        {
            this.updateOrigin(mc, world);
        }

        Particle particle = ((ParticleManagerInvoker) mc.particleEngine).bbs$createParticle(effect,
            this.origin.x + x, this.origin.y + y, this.origin.z + z,
            velocityX, velocityY, velocityZ
        );

        if (particle != null)
        {
            this.particles.add(particle);
        }
    }

    private void updateOrigin(Minecraft mc, ClientLevel world)
    {
        Entity anchor = mc.getCameraEntity();
        double x = anchor == null ? 0D : anchor.getX();
        double z = anchor == null ? 0D : anchor.getZ();

        /* Above the ceiling there are no blocks to collide with, while the
         * chunk underneath is still loaded, so the particles tick normally.
         * 1.21.9: Level.getTopY() (exclusive ceiling) -> HeightLimitView.getTopYInclusive(). */
        this.origin.set(x, world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)) + ORIGIN_HEIGHT, z);
    }

    public void tick()
    {
        Iterator<Particle> it = this.particles.iterator();

        while (it.hasNext())
        {
            Particle particle = it.next();

            try
            {
                particle.tick();
            }
            catch (Exception e)
            {
                /* A particle that throws is dropped rather than taken to the
                 * whole editor. The effect is visible (it disappears), so this
                 * is not a silent failure */
                /* TODO(26.3): particle.markDead(); */
            }

            if (!particle.isAlive())
            {
                it.remove();
            }
        }
    }

    /**
     * Draw the scene through the preview's camera.
     *
     * <p>1.21.11 rewrote particle rendering wholesale: {@code Particle.buildGeometry} is gone and
     * a billboard renders itself into a {@link BillboardParticleSubmittable}, which then submits
     * itself to the frame's command queue as a layered custom. That vanilla tail is useless here —
     * {@code LayeredCustomCommandRenderer} binds the CLIENT framebuffer directly (checked against
     * the bytecode), which would punch the preview onto the screen instead of into the viewport's
     * FBO. So only the head of the path is borrowed: each particle writes its quad into
     * {@link PreviewSubmittable}, which re-routes the vertices straight into a BBS-side
     * {@link RenderType} draw — the same immediate idiom every other UI-viewport draw uses.
     *
     * <p>Non-billboard particles (elder-guardian flash, item pickups — the old CUSTOM sheet) are
     * skipped, exactly as they were on 1.21.1.
     */
    public void render(mchorse.bbs_mod.camera.Camera previewCamera, float transition)
    {
        if (this.particles.isEmpty())
        {
            return;
        }

        CameraInvoker standIn = (CameraInvoker) this.camera;

        standIn.bbs$setPos(
            this.origin.x + previewCamera.position.x,
            this.origin.y + previewCamera.position.y,
            this.origin.z + previewCamera.position.z
        );
        standIn.bbs$setRotation(MathUtils.toDeg(previewCamera.rotation.y), -MathUtils.toDeg(previewCamera.rotation.x));

        /* The quads come out camera-relative in world axes (buildGeometry's contract survived the
         * rewrite), so the VIEW transform must ride the global model-view the layer snapshots at
         * draw — exactly the swap the 1.21.1 scene did around its sheets. Dropping it left the
         * particles drawn under whatever matrix the UI had current: nowhere near the viewport. */
        Matrix4f previousModelView = new Matrix4f(mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix());

        mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix().set(previewCamera.view);

        rendering = true;

        try
        {
            for (Particle particle : this.particles)
            {
                if (particle instanceof SingleQuadParticle quad)
                {
                    try
                    {
                        quad.extract(this.state, this.camera, transition);
                    }
                    catch (Exception e)
                    {
                        /* 26.3: markDead() became remove(); a particle whose extract throws is dead. */
                        particle.remove();
                    }
                }
            }

            this.drawState();
        }
        finally
        {
            rendering = false;

            mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix().set(previousModelView);
        }
    }

    /**
     * 26.3: the submittable is now vanilla's own {@link QuadParticleRenderState} — each particle
     * writes its quad through {@code extract}, and {@code buildLayer} turns one layer into
     * vertices. That is the same head-of-path the 1.21.11 code borrowed; only the collector moved.
     * The vanilla tail (submit to the frame's command queue) is still useless here because it
     * binds the CLIENT framebuffer, so the layers are drawn straight into BBS render types.
     */
    private void drawState()
    {
        CustomVertexConsumerProvider provider = FormUtilsClient.getProvider();

        for (SingleQuadParticle.Layer type : this.state.layers())
        {
            RenderType renderType = this.layer(type);

            this.state.buildLayer(type, provider.getBuffer(renderType));
            provider.draw(renderType);
        }

        this.state.clear();
    }

    private RenderType layer(SingleQuadParticle.Layer type)
    {
        return this.layers.computeIfAbsent(type, (key) ->
        {
            /* NOT key.pipeline(): the vanilla particle pipelines CULL, and the preview's
             * stand-in camera is orbited freely, so quads wind backwards half the time and
             * the GPU drops them — geometry present, screen empty. The BBS particles
             * pipeline is the migrated clone of the vanilla particle shader with cull OFF. */
            RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(BBSShaders.getParticlesPipeline())
                .withTexture("Sampler0", key.textureAtlasLocation())
                .useLightmap();

            String name = key.textureAtlasLocation().getPath().replace('/', '_') + (key.translucent() ? "_translucent" : "_opaque");

            return RenderTypeFactory.create(BBSMod.MOD_ID + "_preview_particles_" + name, setup.createRenderSetup());
        });
    }

    private final QuadParticleRenderState state = new QuadParticleRenderState();
    private final Map<SingleQuadParticle.Layer, RenderType> layers = new WeakHashMap<>();
}
