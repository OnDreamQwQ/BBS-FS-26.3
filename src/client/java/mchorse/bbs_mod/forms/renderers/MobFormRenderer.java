package mchorse.bbs_mod.forms.renderers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.render.picker.PickingReplay;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormRenderCapture;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormSammler;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.forms.renderers.mob.MobPoseApplier;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.forms.renderers.mob.MobRigMatrices;
import mchorse.bbs_mod.forms.renderers.mob.MobRigs;
import mchorse.bbs_mod.forms.renderers.mob.MobStandIn;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.texture.AdoptedTexture;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.joml.Vectors;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.settings.values.core.ValuePose;

import net.minecraft.client.model.geom.ModelPart;
import mchorse.bbs_mod.client.renderer.LightTexture;


import net.minecraft.client.renderer.rendertype.RenderTypes;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.math.Axis;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.renderer.rendertype.RenderType;
public class MobFormRenderer extends FormRenderer<MobForm> implements ITickable
{
    private final MatrixCache bones = new MatrixCache();

    /**
     * The parts a pose has pulled away from their rest values, with the values they had before —
     * written by {@code MobFormPose.auflegen} and unwound by {@code MobFormPose.zuruecksetzen} in
     * the same call that laid them down.
     *
     * <p>Keyed by part identity: the parts belong to the renderer's shared model, so two entities
     * of one kind hand out the same instances, and a name-interned map would collide.</p>
     */
    private static final Map<ModelPart, Transform> CACHE = new IdentityHashMap<>();

    /**
     * Whoever is drawing a mob form right now, for {@link #getCurrentPose()} and its two
     * companions. Set at the top of {@link #render3D} and cleared at its end, which is the window
     * the state snapshot is taken in — see {@code MobFormPose.stempeln}.
     */
    private static MobFormRenderer aktuell;

    /** The vanilla entity this form renders through, kept in step with the form's actor — see {@link MobStandIn}. */
    private final MobStandIn standIn = new MobStandIn();

    private Entity entity;

    public static MobRig getRig(MobForm form)
    {
        return FormUtilsClient.getRenderer(form) instanceof MobFormRenderer renderer ? renderer.getRig() : null;
    }

    public MobFormRenderer(MobForm form)
    {
        super(form);
    }

    @Override
    public boolean usesCollector()
    {
        return true;
    }

    /**
     * The table {@code MobFormPose} saves vanished part values in before laying a pose on, and
     * reads back when it unwinds one.
     */
    public static Map<ModelPart, Transform> getCache()
    {
        return CACHE;
    }

    /** The pose of the form being drawn right now, or null when no mob form is drawing. */
    public static Pose getCurrentPose()
    {
        return aktuell == null ? null : aktuell.form.pose.get();
    }

    /** Its pose overlay, the track that blends over the pose. */
    public static Pose getCurrentPoseOverlay()
    {
        return aktuell == null ? null : aktuell.form.poseOverlay.get();
    }

    /** The extra pose tracks stamped over both, in their own order. */
    public static List<ValuePose> getCurrentOverlays()
    {
        return aktuell == null ? List.of() : aktuell.form.additionalOverlays;
    }

    private Pose getCombinedPose()
    {
        this.form.syncOverlayTracks();
        return MobPoseApplier.merge(this.form.pose.get(), this.form.poseOverlay.get(), this.form.additionalOverlays);
    }

    @Override
    public List<String> getBones()
    {
        MobRig rig = this.getRig();

        return rig == null ? super.getBones() : rig.getGroupKeysInHierarchyOrder();
    }

    @Override
    public IBoneHierarchy getBoneHierarchy()
    {
        return this.getRig();
    }

    /**
     * The skeleton of the vanilla model this form renders through, or null while there is no
     * entity yet or the entity does not render through a living entity renderer.
     */
    public MobRig getRig()
    {
        this.ensureEntity();

        if (this.entity != null)
        {
            net.minecraft.client.renderer.entity.EntityRenderer<?, ?> gerendert =
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(this.entity);

            /* TEMP(debug) [BBS-MOB]: which vanilla renderer the form stands in for. A mob form that
             * falls back to a generic living renderer shows that renderer's texture, not the mob's. */
            if (mchorse.bbs_mod.forms.ItemProbe.einmal("mob-rig-" + this.form.mobID.get()))
            {
                mchorse.bbs_mod.forms.ItemProbe.zeile("rig src=mob mob=" + this.form.mobID.get()
                    + " entity=" + this.entity.getType()
                    + " renderer=" + (gerendert == null ? "null" : gerendert.getClass().getSimpleName()));
            }

            if (gerendert instanceof LivingEntityRenderer renderer)
            {
                return MobRigs.of(renderer.getModel());
            }
        }

        return null;
    }

    /**
     * Claims one pick id for the form and one per bone, in the order the parts drew with (see
     * {@code MobRenderContext.partLight}). Same contract as the model form's
     * {@code ModelInstance.fillStencilMap}: the shader adds the part's offset to the form's base
     * id, so the registration order here IS the decoding table.
     */
    @Override
    protected void updateStencilMap(FormRenderingContext context)
    {
        MobRig rig = this.getRig();

        context.stencilMap.addPicking(this.form, "");

        if (rig != null)
        {
            for (ModelPart part : rig.ordered())
            {
                context.stencilMap.addPicking(this.form, rig.name(part));
            }
        }
    }

    private boolean hasBoundBodyParts()
    {
        for (BodyPart part : this.form.parts.getAllTyped())
        {
            if (!part.bone.get().isEmpty())
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Body parts bound to a bone ride that bone's frame; the rest stay exactly where they were,
     * in the form's own space. Only parts that name a bone the model actually has move, so nothing
     * that was authored before mob bones existed shifts underfoot.
     */
    @Override
    public void renderBodyParts(FormRenderingContext context)
    {
        /* Where the bones are, for the parts that ride one. Asked for only when something is bound,
         * because it walks the whole part tree; the mob's own draw is over by now (bodies render
         * after render3D), so the evaluation is free to write and restore the shared model. */
        if (this.hasBoundBodyParts())
        {
            MobRigMatrices.evaluate(this.entity, this.getRig(), this.getCombinedPose(), null, context.getTransition(), this.bones);
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Matrix4f matrix = part.filterBoneMatrix(this.bones.get(part.bone.get()).matrix());

            if (matrix == null)
            {
                this.renderBodyPart(part, context);

                continue;
            }

            context.stack.pushPose();
            if (context.world != null)
            {
                context.world.pushPose();
            }

            MatrixStackUtils.scale(context.stack, matrix);
            if (context.world != null)
            {
                MatrixStackUtils.scale(context.world, matrix);
            }

            this.renderBodyPart(part, context);

            context.stack.popPose();
            if (context.world != null)
            {
                context.world.popPose();
            }
        }

        this.bones.clear();
    }

    /**
     * The same bones, asked for outside a render - what the gizmo, the anchor system, trackers and
     * the motion path read. Body parts recurse through their bone's frame, so a form anchored to a
     * mob's head resolves under {@code <path>/head} the way a model form's bones do.
     */
    @Override
    public void collectMatrices(IEntity entity, PoseStack stack, MatrixCache matrices, String prefix, float transition)
    {
        this.ensureEntity();

        Matrix4f mm = new Matrix4f();
        Matrix4f oo = new Matrix4f();

        stack.pushPose();
        this.applyTransforms(stack, true, transition);
        oo.set(stack.last().pose());
        stack.popPose();

        stack.pushPose();
        this.applyTransforms(stack, false, transition);
        mm.set(stack.last().pose());

        matrices.put(prefix, mm, oo);

        MatrixCache collected = new MatrixCache();

        MobRigMatrices.evaluate(this.entity, this.getRig(), this.getCombinedPose(), null, transition, collected);

        for (Map.Entry<String, MatrixCacheEntry> entry : collected.entrySet())
        {
            Matrix4f matrix = new Matrix4f();
            Matrix4f o = new Matrix4f();

            stack.pushPose();
            MatrixStackUtils.scale(stack, entry.getValue().matrix());
            matrix.set(stack.last().pose());
            stack.popPose();

            stack.pushPose();
            MatrixStackUtils.scale(stack, entry.getValue().origin());
            o.set(stack.last().pose());
            stack.popPose();

            matrices.put(StringUtils.combinePaths(prefix, entry.getKey()), matrix, o);
        }

        for (BodyPart part : this.form.parts.getAllTyped())
        {
            Form form = part.getForm();

            if (form == null)
            {
                continue;
            }

            Matrix4f matrix = part.filterBoneMatrix(collected.get(part.bone.get()).matrix());

            stack.pushPose();

            if (matrix != null)
            {
                MatrixStackUtils.scale(stack, matrix);
            }

            MatrixStackUtils.applyTransform(stack, part.transform.get());
            FormUtilsClient.getRenderer(form).collectMatrices(entity, stack, matrices, StringUtils.combinePaths(prefix, part.getId()), transition);

            stack.popPose();
        }

        stack.popPose();
    }

    private void bindTexture()
    {
        Link link = this.form.texture.get();

        if (link != null)
        {
            BBSModClient.getTextures().bindTexture(link);
        }
    }

    private void ensureEntity()
    {
        this.entity = this.standIn.ensure(this.form.mobID.get(), this.form.mobNBT.get(), this.form.slim.get(), this.form.isPlayer());
    }

    /** ref MobFormRenderer.java:180-185: the stand-in also learns which actor it is standing in for, so
     * {@code PlayerBodyState.extract} can put the recorded pose onto the extracted state. */
    private void ensureEntity(IEntity source, float delta)
    {
        this.entity = this.standIn.ensure(this.form.mobID.get(), this.form.mobNBT.get(),
            mchorse.bbs_mod.film.capture.PlayerAppearance.slim(this.form, source, delta), this.form.isPlayer());

        if (source != null && this.entity != null)
        {
            mchorse.bbs_mod.film.capture.PlayerBodyState.prepare(source, this.entity);
        }
    }

    @Override
    protected void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        this.ensureEntity();

        if (this.entity != null)
        {
            /* List/icon preview goes through the special GUI element FBO pass, same as
             * item/block/model forms — a direct immediate draw can't composite in the
             * two-phase GUI (1.21.6+). */
            this.submitUIPreview(context, x1, y1, x2, y2);
        }
    }

    @Override
    public void renderUIPreview(PoseStack stack, float angle, float transition, int x1, int y1, int x2, int y2)
    {
        if (this.entity == null)
        {
            return;
        }

        Matrix4f uiMatrix = getUIPreviewMatrix(angle, y1, y2);
        float scale = this.form.uiScale.get();
        float width = this.entity.getBbWidth();
        float height = this.entity.getBbHeight();

        /* Big mobs are normalized into the cell, exactly like the 1.21.1 preview did. */
        scale = scale * Math.min(1.8F / Math.max(width, height), 1F);

        stack.pushPose();
        MatrixStackUtils.scale(stack, uiMatrix);
        stack.scale(scale, scale, scale);

        if (!this.form.mobID.get().equals("minecraft:ender_dragon"))
        {
            stack.rotate(com.mojang.math.Axis.YP.rotation(MathUtils.PI));
        }

        stack.last().normal().getScale(Vectors.EMPTY_3F);
        stack.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

        this.renderEntity(stack, transition, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);

        stack.popPose();
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        this.ensureEntity();

        if (this.entity == null)
        {
            return;
        }

        /* The window MobFormPose.stempeln reads the pose in: open for the whole draw, so the
         * snapshot taken while the entity is submitted sees this form and nobody else's. */
        MobFormRenderer previous = aktuell;
        aktuell = this;

        try
        {
            this.render3DWindow(context, cached0());
        }
        finally
        {
            aktuell = previous;
        }
    }

    private Matrix4f cached0()
    {
        return new Matrix4f(mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix());
    }

    private void render3DWindow(FormRenderingContext context, Matrix4f cached)
    {
        if (context.isPicking())
        {
            this.setupTarget(context);
        }

        context.stack.pushPose();

        if (context.world != null)
        {
            context.world.pushPose();
        }

        if (this.form.mobID.get().equals("minecraft:ender_dragon"))
        {
            context.stack.rotate(com.mojang.math.Axis.YP.rotation(MathUtils.PI));

            if (context.world != null)
            {
                context.world.rotate(com.mojang.math.Axis.YP.rotation(MathUtils.PI));
            }
        }

        if (this.entity instanceof LivingEntity entity)
        {
            int v = context.overlay >> 16 & 0xFFFF;

            /* The damage flash: the render state derives the red overlay from hurtTime, so the
             * BBS overlay coordinate is translated back into it before the state snapshot. */
            entity.hurtTime = v != 10 ? 100 : 0;
        }

        if (context.isPicking())
        {
            /* The same draw, captured off its vanilla layers and replayed through the picker
             * pipeline (see PickingReplay) — 1.21.1 picked these forms by swapping the global
             * shader, and the pipeline system has no global program to swap. The parts write
             * their own bone ids into the light channel while the context says it is picking
             * (ModelPartMixin), which is what makes a mob pickable limb by limb; the light
             * argument therefore goes in clean. */
            FormRenderCapture.begin();

            Map<RenderType, List<FormRenderCapture.Captured>> captured;

            try
            {
                this.renderEntity(context.stack, context.getTransition(), 0, context.overlay, context.stencilMap);
            }
            finally
            {
                captured = FormRenderCapture.end();
            }

            PickingReplay.draw(captured);
        }
        else
        {
            /* Publishing the form's camera-space origin opts its translucent layers (slime
             * bodies, ghost textures) into the deferred sorted pass. */
            Vector3f origin = context.stack.last().pose().getTranslation(new Vector3f());

            FormTranslucentQueue.setSortOrigin(new Matrix4f(mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix()).transformPosition(origin));

            this.renderEntity(context.stack, context.getTransition(), context.light, context.overlay, null);

            FormTranslucentQueue.setSortOrigin(null);
        }

        context.stack.popPose();

        if (context.world != null)
        {
            context.world.popPose();
        }

        /* Restore the shared model-view in case a command renderer touched it — the 2D UI batch
         * inherits it when a MobForm is nested as a body part inside a list preview. */
        mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix().set(cached);
    }

    /**
     * The shared draw path: snapshot the entity into a render state, submit it into BBS's private
     * command queue and flush the queue synchronously through the BBS provider. See
     * {@link QueueDispatch} for why the private queue exists at all.
     */
    private void renderEntity(PoseStack stack, float transition, int light, int overlay, StencilMap stencilMap)
    {
        /* A GUI/item phase carries a collector (FormSammler); the entity renderer then submits into
         * it instead of the private BBS queue. The world path has no active FormSammler. */
        SubmitNodeCollector sammler = FormSammler.aktiv();
        CustomVertexConsumerProvider consumers = sammler != null ? FormUtilsClient.getProvider(sammler) : FormUtilsClient.getProvider();
        EntityRenderDispatcher manager = Minecraft.getInstance().getEntityRenderDispatcher();

        /* Resolves (and caches) the part map as a side effect, for the pose below. */
        this.getBones();

        /* ref MobFormRenderer.java:214: the state comes through PlayerBodyState, which also applies the
         * recorded pose when a source was prepared (ref:184). The former field-reset block is gone: ref
         * sets nothing but lightCoords, and its `leashStates.clear()` was the NullPointerException in the
         * 17:06 log — the list is null unless the entity is leashed (javap: no initialiser). */
        EntityRenderState state = mchorse.bbs_mod.film.capture.PlayerBodyState.extract(this.entity, transition);

        state.lightCoords = light;

        /* Publish the rig and the pose for the length of this flush: the parts take their final
         * vanilla angles inside ModelCommandRenderer, at flush time, so the pose can only be added
         * there (see ModelCommandRendererMixin). */
        MobRenderContext mob = MobRenderContext.push(this.getRig(), this.getCombinedPose(), null).picking(stencilMap);

        /* The custom-texture feature: 1.21.1 GL-bound the texture over the first drawn layer
         * (the body). Textures are per-layer now, so the first requested layer of this flush is
         * remapped onto an entity layer carrying the form's texture instead. */
        Link textureLink = this.form.texture.get();

        if (textureLink != null)
        {
            Texture texture = BBSModClient.getTextures().getTexture(textureLink);
            Identifier adopted = AdoptedTexture.identifier(texture);
            boolean[] first = {true};

            consumers.setLayerMapper((layer) ->
            {
                if (first[0])
                {
                    first[0] = false;

                    return RenderTypes.entityTranslucent(adopted);
                }

                return null;
            });
        }

        try
        {
            boolean sofort = consumers.sammler() == null;

            manager.submit(state, QueueDispatch.cameraState(), 0D, 0D, 0D, stack, sofort ? QueueDispatch.queue() : consumers.sammler());

            if (sofort)
            {
                QueueDispatch.flush();
            }
            consumers.draw();
        }
        finally
        {
            consumers.setLayerMapper(null);
            mob.pop();
        }
    }

    @Override
    public void tick(IEntity entity)
    {
        /* ref MobFormRenderer.java:382 */
        this.ensureEntity(entity, 0F);
        this.standIn.tick(entity);
    }

}
