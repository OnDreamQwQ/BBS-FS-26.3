package mchorse.bbs_mod.client.renderer.entity;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.systems.RenderSystem;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.renderer.DeathPose;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.cubic.render.vanilla.ArmorRenderer;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;


import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Pose;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;

public class ActorEntityRenderer extends EntityRenderer<ActorEntity, ActorEntityRenderer.ActorRenderState>
{

    /**
     * The form + vanilla-entity context cannot be carried on a vanilla render state, so the actual
     * BBS form rendering still reads off the live {@link ActorEntity}. It rides on the state the
     * frame is drawn from and never on the renderer: 1.21.11 fills the render states of every entity
     * first (LevelRenderer#fillEntityRenderStates) and draws them only afterwards
     * (LevelRenderer#pushEntityRenders), so a field on the renderer holds whichever actor was
     * extracted last - and every actor of the film gets drawn with that one's form and pose.
     */
    public static class ActorRenderState extends LivingEntityRenderState
    {
        public ActorEntity entity;
        public float tickDelta;
    }

    /**
     * Armor on an actor is drawn by the same class the vanilla humanoid renderer uses. It needs
     * the actor's model set, which only the renderer context carries, so it is built once here
     * and handed to {@code ModelFormRenderer.renderArmor()} through this static (the reference
     * build does exactly the same, bytecode-verified: {@code new ArmorRenderer(new HumanoidModel(
     * ctx.bakeLayer(ModelLayers.PLAYER_ARMOR.legs())), new HumanoidModel(ctx.bakeLayer(
     * ModelLayers.PLAYER_ARMOR.chest())), ctx)}).
     */
    public static ArmorRenderer armorRenderer;

    public ActorEntityRenderer(EntityRendererProvider.Context ctx)
    {
        super(ctx);

        armorRenderer = new ArmorRenderer(
            new HumanoidModel(ctx.bakeLayer(ModelLayers.PLAYER_ARMOR.legs())),
            new HumanoidModel(ctx.bakeLayer(ModelLayers.PLAYER_ARMOR.chest())),
            ctx
        );


        /* The film draws an actor's shadow itself, sized and offset by the replay. A vanilla shadow
         * underneath would be a second one, at a fixed size nobody asked for. */
        this.shadowRadius = 0F;
    }

    @Override
    public ActorRenderState createRenderState()
    {
        return new ActorRenderState();
    }

    
    /**
     * 26.3 names the state-filling hook {@code extractRenderState} and the draw hook
     * {@code submit}. The 1.21.x spellings this file carried ({@code updateRenderState},
     * {@code render}) override nothing, so the entity system never called them - compiles
     * clean, draws nothing.
     */
    @Override
    public void extractRenderState(ActorEntity entity, ActorRenderState state, float tickDelta)
    {
        /* The vanilla extraction is the outer half of the per-entity task that the engine aborts wholesale
         * ("Extracting render state for an entity in world"), so a throw in here costs the whole level and
         * leaves the screen showing only the sky. Guard it, and prove where the id is actually read. */
        try
        {
            super.extractRenderState(entity, state, tickDelta);
        }
        catch (IllegalStateException unassigned)
        {
            EntityId.reportOnce("ActorEntityRenderer.extractRenderState/super", unassigned);
        }

        state.entity = entity;
        state.tickDelta = tickDelta;

        /* 26.3's LivingEntityRenderState field is {@code bodyRot}, and the helper is
         * Mth.rotLerp - there is no lerpAngleDegrees in this version. */
        state.bodyRot = Mth.rotLerp(tickDelta, entity.yBodyRotO, entity.yBodyRot);
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + tickDelta : 0F;

        /* The red damage flash, exactly as LivingEntityRenderer derives it: a blow OR a death. The
         * death half is what keeps the body red for the whole fall - this renderer extends
         * EntityRenderer and fills the living state itself, so nothing else was setting it.
         * The field is {@code hasRedOverlay} in 26.3, not {@code hurt}. */
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        state.pose = entity.getPose();
        state.isInvisible = entity.isInvisible();
    }

    
    @Override
    public void submit(ActorRenderState state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState)
    {
        ActorEntity entity = state.entity;

        /* A film running on this client draws its own actors, from their keyframes — drawing them
         * here as well would be a second body, a frame behind the first. This is for everyone else:
         * a player who happens to be standing in someone else's scene still sees the cast. */
        if (entity != null && BBSModClient.getFilms().isActorDrawn(EntityId.of(entity)))
        {
            return;
        }

        super.submit(state, matrices, queue, cameraState);

        if (entity == null || !this.isVisible(state))
        {
            return;
        }

        matrices.pushPose();

        int overlay = 0;

        this.setupTransforms(state, matrices);

        /* TODO(1.21.11 render): blend/depth state is now pipeline-encoded; the explicit
         * RenderSystem.enableBlend/enableDepthTest toggles were removed. */
        Form form = entity.getForm();

        /* An actor standing in the world is a world draw, so it goes inside the world-forms span —
         * the same rule the morph's first-person arm and a held model item already follow. Outside it
         * the draw takes the shared {@code bbs:pipeline/model}, which carries no shaderpack program
         * assignment ("Missing program bbs:pipeline/model in override list" in the log), so under a
         * pack the actor came out ghosted while every replay the film editor draws itself — those go
         * through the span — stayed solid. That asymmetry was the whole bug report: the actor turns
         * see-through the moment shaders are on. */
        boolean prevWorldForms = BBSRendering.beginWorldForms();

        try
        {
            FormUtilsClient.render(form, new FormRenderingContext()
                .set(FormRenderType.ENTITY, entity.getFormEntity(), matrices, state.lightCoords, overlay, state.tickDelta)
                .camera(Minecraft.getInstance().gameRenderer.mainCamera())
                .collector(queue));
        }
        finally
        {
            BBSRendering.endWorldForms(prevWorldForms);

            matrices.popPose();
        }
    }

    protected boolean isVisible(LivingEntityRenderState state)
    {
        return !state.isInvisible;
    }

    protected void setupTransforms(LivingEntityRenderState state, PoseStack matrices)
    {
        if (!state.hasPose(Pose.SLEEPING))
        {
            matrices.rotateDegrees(Axis.YP, -state.bodyRot);
        }

        DeathPose.apply(matrices, state.deathTime);
    }
}
