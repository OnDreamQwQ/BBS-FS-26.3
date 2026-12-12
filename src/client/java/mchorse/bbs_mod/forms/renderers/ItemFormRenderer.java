package mchorse.bbs_mod.forms.renderers;
import mchorse.bbs_mod.utils.GuiSubmitStub;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.render.picker.PickingReplay;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormRenderCapture;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.item.ItemModelResolver;
import mchorse.bbs_mod.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;


import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import mchorse.bbs_mod.forms.QueueDispatch;
public class ItemFormRenderer extends FormRenderer<ItemForm>
{
    /* Reused per render to avoid per-frame allocation; the form renderers run single-threaded on the
     * client render thread (same assumption as BlockFormRenderer.color). clearAndUpdate() wipes it first. */
    private static final ItemStackRenderState renderState = new ItemStackRenderState();

    public ItemFormRenderer(ItemForm form)
    {
        super(form);
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        /* List/icon preview: submit a special GUI element so the item draws off-screen during the GUI prepare
         * phase. A direct immediate item draw is dropped by the two-phase GUI here (so the item was invisible in
         * form/morph/replay lists), and it also inherited whatever Lighting state happened to be set (dark
         * in the form-properties editor until the window lost focus). The FBO render pass composites correctly AND
         * binds the form-preview diffuse lighting in the picture-in-picture pass.lights() — fixing both symptoms.
         * Same path as BlockForm / ModelForm. */
        if (mchorse.bbs_mod.forms.ItemProbe.einmal("item-ui-route-" + this.form.uiScale.get()))
        {
            mchorse.bbs_mod.forms.ItemProbe.zeile("entry src=item-ui route=special-element scale=" + this.form.uiScale.get());
        }

        this.submitUIPreview(context, x1, y1, x2, y2);
    }

    @Override
    public void renderUIPreview(PoseStack stack, float angle, float transition, int x1, int y1, int x2, int y2)
    {
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

        /* The base renderer pre-translated the stack to the cell (centre, 0.85*height down) + scale(f,f,-f); apply
         * the rest of the original getUIMatrix framing here (cell scale + 22.5 tilt + cursor yaw), then the same
         * recolor + command-queue item draw renderInUI/render3D use. No -0.5 block centering — items render
         * centred at the origin. */
        Matrix4f uiMatrix = getUIPreviewMatrix(angle, y1, y2);

        stack.pushPose();
        MatrixStackUtils.scale(stack, uiMatrix);
        stack.scale(this.form.uiScale.get(), this.form.uiScale.get(), this.form.uiScale.get());

        stack.last().normal().getScale(Vectors.EMPTY_3F);
        stack.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

        Color set = Color.white();
        FormColorBlend.blend(set, this.form.color.get());

        consumers.setSubstitute(BBSRendering.getColorConsumer(set));
        consumers.setUI(true);
        renderItem(this.form.stack.get(), this.form.modelTransform.get(), stack, consumers, Minecraft.getInstance().level, LightTexture.FULL_BLOCK, OverlayTexture.NO_OVERLAY);
        consumers.draw();
        consumers.setUI(false);
        consumers.setSubstitute(null);

        stack.popPose();
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();
        int light = context.light;

        context.stack.pushPose();

        if (context.isPicking())
        {
            /* Picking: capture the item's vanilla-layer geometry and replay it through the
             * picker_models pipeline into the stencil — the global-shader swap 1.21.1 used has no
             * 1.21.5+ equivalent, the capture+replay does the same job. */
            this.setupTarget(context);

            FormRenderCapture.begin();

            Map<RenderType, List<FormRenderCapture.Captured>> captured;

            try
            {
                Level pickWorld = context.entity == null ? null : context.entity.level();

                renderItem(this.form.stack.get(), this.form.modelTransform.get(), context.stack, consumers, pickWorld, 0, context.overlay);
                consumers.draw();
            }
            finally
            {
                captured = FormRenderCapture.end();
            }

            PickingReplay.draw(captured);

            context.stack.popPose();

            return;
        }

        /* TODO(1.21.11 render): RenderSystem.enableBlend() is gone; blend state now lives in each
         * RenderLayer's RenderPipeline. */
        CustomVertexConsumerProvider.hijackVertexFormat((l) -> {});

        BlockFormRenderer.color.set(context.color);
        FormColorBlend.blend(BlockFormRenderer.color, this.form.color.get());

        /* Publishing the form's camera-space origin opts its translucent layers into the
         * deferred sorted pass (see CustomVertexConsumerProvider#draw(RenderLayer)). */
        if (!context.isPicking())
        {
            Vector3f origin = context.stack.last().pose().getTranslation(new Vector3f());

            FormTranslucentQueue.setSortOrigin(new Matrix4f(mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix()).transformPosition(origin));
        }

        consumers.setSubstitute(BBSRendering.getColorConsumer(BlockFormRenderer.color));

        /* 1.21.1 called renderItem(stack, modelTransform, light, overlay, context.stack, consumers,
         * entity world, 0). Same faithful command-queue replacement as renderInUI. */
        Level world = context.entity == null ? null : context.entity.level();

        renderItem(this.form.stack.get(), this.form.modelTransform.get(), context.stack, consumers, world, light, context.overlay);
        consumers.draw();
        consumers.setSubstitute(null);
        FormTranslucentQueue.setSortOrigin(null);

        CustomVertexConsumerProvider.clearRunnables();

        context.stack.popPose();

        /* TODO(1.21.11 render): RenderSystem.enableDepthTest() was removed in 1.21.5; depth testing is
         * now encoded per RenderLayer via DepthTestFunction on its pipeline. */
    }

    /**
     * Faithful 1.21.11 replacement for the removed high-level {@code ItemModelResolver.renderItem(ItemStack, ...,
     * MultiBufferSource, ...)} overload used by the 1.21.1 renderer.
     *
     * <p>The 1.21.4 item-model rewrite resolves an {@link ItemStack} into an {@link ItemStackRenderState} of baked
     * draw layers, then renders it into an {@code SubmitNodeCollector} (bypassing
     * {@link net.minecraft.client.renderer.MultiBufferSource}). To preserve the BBS recolor/picking hook
     * (which works by substituting the {@code MultiBufferSource}), we:</p>
     * <ol>
     *     <li>resolve the stack into per-layer item commands via {@link ItemModelManager#clearAndUpdate} +
     *     {@link ItemStackRenderState#render} into a private {@link OrderedRenderCommandQueueImpl};</li>
     *     <li>replay each queued {@code ItemCommand} through the surviving low-level static
     *     {@link ItemModelResolver#renderItem(ItemDisplayContext, PoseStack, net.minecraft.client.renderer.MultiBufferSource, int, int, int[], java.util.List, net.minecraft.client.render.RenderLayer, ItemStackRenderState.Glint)}
     *     (which still accepts a {@code MultiBufferSource}) feeding the BBS {@code consumers}.</li>
     * </ol>
     * This mirrors what {@link net.minecraft.client.render.command.ItemCommandRenderer} does internally, but
     * routes geometry through the recolor provider instead of the engine's {@code BufferSource}.
     *
     * <p>Also the shared held-item renderer: {@code ModelFormRenderer.renderItems} draws the items a form
     * holds on its bones through here (the 1.21.1 high-level renderItem it used is gone the same way).
     */
    public static void renderItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack matrices, CustomVertexConsumerProvider consumers, Level world, int light, int overlay)
    {
        renderItem(stack, displayContext, matrices, consumers, world, light, overlay, null);
    }

    /**
     * The same, for an item held by a body: the holder answers vanilla's model predicates (a bow
     * bends and shows its arrow, a shield blocks, a trident lifts). 1.21.4+ takes it as the
     * {@link net.minecraft.util.HeldItemContext} of the resolve, which {@link LivingEntity}
     * implements - the seed is vanilla's own from {@code ItemModelResolver.updateForLivingEntity}.
     */
    public static void renderItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack matrices, CustomVertexConsumerProvider consumers, Level world, int light, int overlay, LivingEntity holder)
    {
        if (stack == null || stack.isEmpty())
        {
            return;
        }

        ItemModelResolver resolver = Minecraft.getInstance().getItemModelResolver();

        /* Resolve the item into baked per-layer geometry (replaces 1.21.1's implicit model resolution inside
         * the old renderItem). Without a holder this is what updateForNonLivingEntity passes for a
         * free-standing item: no HeldItemContext and seed 0. */
        ItemStackRenderState renderState = new ItemStackRenderState();

        if (holder != null)
        {
            /* The holder answers vanilla's model predicates (a bow bends, a shield blocks). */
            resolver.updateForLiving(renderState, stack, displayContext, holder);
        }
        else
        {
            /* ⚠️ Vanillas updateForNonLiving ruft entity.level() OHNE Nullpruefung (javap 26.3:
             * invokevirtual Entity.level direkt vor updateForTopItem) und wirft bei null ein NPE.
             * ref umgeht das, indem es gar nicht erst dorthin geht: es loest ausschliesslich ueber
             * updateForTopItem(..., mc.level, null, 0) auf (ref ItemFormRenderer.java:66). Genau
             * so hier -- der Level darf null sein, der ItemOwner ist bei einem freistehenden
             * Gegenstand keiner. */
            resolver.updateForTopItem(renderState, stack, displayContext, Minecraft.getInstance().level, null, 0);
        }

        /* 26.3 has no immediate ordered command queue: the resolved state submits itself into a
         * SubmitNodeCollector. The BBS recolor hook (which substituted the old MultiBufferSource) cannot
         * intercept that path, so items render with their own colours -- tinting an item form is a no-op
         * rather than a missing item.
         *
         * ⚠️ The collector has to be the one the current phase executes (ref: consumers.sammler(),
         * ItemFormRenderer.java:61-68), not the global world storage: in the GUI, PiP and item-icon
         * phases nothing drains QueueDispatch.queue(), so the submission was lost there while the same
         * code looked correct in the world. */
        SubmitNodeCollector collector = mchorse.bbs_mod.forms.FormSammler.aktiv();

        /* TEMP(debug) [BBS-ITEM]: collector present or not decides whether the item is
         * submitted at all in this phase (world / GUI / item-icon). */
        if (mchorse.bbs_mod.forms.ItemProbe.einmal("item-collector-" + displayContext + "-" + (collector != null)))
        {
            mchorse.bbs_mod.forms.ItemProbe.zeile("submit src=item-form ctx=" + displayContext + " collector=" + (collector != null ? "non-null" : "null"));
        }

        if (collector != null)
        {
            renderState.submit(matrices, collector, light, overlay, 0);
        }
    }
}
