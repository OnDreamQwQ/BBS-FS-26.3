package mchorse.bbs_mod.forms.renderers;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.render.picker.PickingReplay;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import mchorse.bbs_mod.forms.FormRenderCapture;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormSammler;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.renderers.utils.FluidVertexConsumer;
import mchorse.bbs_mod.forms.renderers.utils.FormColorBlend;
import mchorse.bbs_mod.forms.renderers.utils.FormOverlay;
import mchorse.bbs_mod.forms.renderers.utils.SingleBlockRenderView;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.OverlayBlend;
import mchorse.bbs_mod.utils.joml.Vectors;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import mchorse.bbs_mod.forms.structure.BakedStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.Sheets;
import mchorse.bbs_mod.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

public class BlockFormRenderer extends FormRenderer<BlockForm>
{
    public static final Color color = new Color();

    private final SingleBlockRenderView fluidView = new SingleBlockRenderView();

    private BlockEntity blockEntity;
    private BlockState blockEntityState;

    public BlockFormRenderer(BlockForm form)
    {
        super(form);
    }

    @Override
    public boolean usesCollector()
    {
        return true;
    }

    @Override
    public void renderInUI(UIContext context, int x1, int y1, int x2, int y2)
    {
        /* List/icon preview: submit a special GUI element so the block draws off-screen during the GUI prepare
         * phase (two-phase GUI drops a direct immediate draw here). the picture-in-picture pass calls back into
         * renderUIPreview inside the FBO render pass — same path as ModelForm. */
        this.submitUIPreview(context, x1, y1, x2, y2);
    }

    @Override
    public void renderUIPreview(PoseStack stack, float angle, float transition, int x1, int y1, int x2, int y2)
    {
        CustomVertexConsumerProvider consumers = FormUtilsClient.getProvider();

        /* The base renderer pre-translated the stack to the cell (centre, 0.85*height down) + scale(f,f,-f);
         * apply the rest of the original getUIMatrix framing here, then the original block post-ops + draw
         * (renderBlockAsEntity + consumers.draw, the same path render3D uses, confirmed working in-world). */
        Matrix4f uiMatrix = getUIPreviewMatrix(angle, y1, y2);

        stack.pushPose();
        try
        {
            MatrixStackUtils.scale(stack, uiMatrix);
            stack.scale(this.form.uiScale.get(), this.form.uiScale.get(), this.form.uiScale.get());
            stack.translate(-0.5F, 0F, -0.5F);

            stack.last().normal().getScale(Vectors.EMPTY_3F);
            stack.last().normal().scale(1F / Vectors.EMPTY_3F.x, -1F / Vectors.EMPTY_3F.y, 1F / Vectors.EMPTY_3F.z);

            Color set = Color.white();
            FormColorBlend.blend(set, this.form.color.get());

            Color overlay = this.form.overlayColor.get();
            boolean overlayActive = OverlayBlend.isActive(overlay);

            if (overlayActive)
            {
                FormOverlay.swatch(overlay);
            }

            consumers.setSubstitute(BBSRendering.getColorConsumer(set));
            consumers.setUI(true);
            consumers.setLayerMapper(overlayActive ? FormOverlay::withOverlay : null);
            this.renderBlock(stack, consumers, LightTexture.FULL_BLOCK, OverlayTexture.NO_OVERLAY, false);
            consumers.setLayerMapper(null);
            consumers.draw();
        }
        finally
        {
            consumers.setLayerMapper(null);
            consumers.setUI(false);
            consumers.setSubstitute(null);
            stack.popPose();
        }
    }

    @Override
    protected void render3D(FormRenderingContext context)
    {
        /* A GUI/item phase carries a collector (FormSammler); the block entity renderer and the
         * block model then have to submit into it instead of opening their own vertex batch.
         * The world path has no active FormSammler and keeps the immediate provider. */
        SubmitNodeCollector sammler = FormSammler.aktiv();
        CustomVertexConsumerProvider consumers = sammler != null ? FormUtilsClient.getProvider(sammler) : FormUtilsClient.getProvider();
        int light = context.light;

        context.stack.pushPose();
        if (context.world != null)
        {
            context.world.pushPose();
        }
        context.stack.translate(-0.5F, 0F, -0.5F);
        if (context.world != null)
        {
            context.world.translate(-0.5F, 0F, -0.5F);
        }

        Color overlay = this.form.overlayColor.get();
        boolean overlayActive = !context.isPicking() && OverlayBlend.isActive(overlay);

        if (overlayActive)
        {
            FormOverlay.swatch(overlay);
        }

        if (context.isPicking())
        {
            /* Picking: capture the block's vanilla-layer geometry and replay it through the
             * picker_models pipeline into the stencil (see PickingReplay — the 1.21.1 global-shader
             * swap has no equivalent, the capture+replay does the same job). */
            this.setupTarget(context);

            FormRenderCapture.begin();

            Map<RenderType, List<FormRenderCapture.Captured>> captured;

            try
            {
                this.renderBlock(context.stack, consumers, 0, context.overlay, true);
                consumers.draw();
            }
            finally
            {
                captured = FormRenderCapture.end();
            }

            PickingReplay.draw(captured);

            context.stack.popPose();

            if (context.world != null)
            {
                context.world.popPose();
            }

            return;
        }

        color.set(context.color);
        FormColorBlend.blend(color, this.form.color.get());

        /* Publishing the form's camera-space origin opts its translucent layers into the
         * deferred sorted pass (see CustomVertexConsumerProvider#draw(RenderType)); the
         * picking branch above never publishes, so the stencil keeps every pixel. */
        if (!context.isPicking())
        {
            Vector3f origin = context.stack.last().pose().getTranslation(new Vector3f());

            FormTranslucentQueue.setSortOrigin(new Matrix4f(mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix()).transformPosition(origin));
        }

        consumers.setSubstitute(BBSRendering.getColorConsumer(color));
        consumers.setLayerMapper(overlayActive ? FormOverlay::withOverlay : null);
        this.renderBlock(context.stack, consumers, light, context.overlay, context.isPicking());
        consumers.setLayerMapper(null);
        consumers.draw();
        consumers.setSubstitute(null);
        FormTranslucentQueue.setSortOrigin(null);

        context.stack.popPose();
        if (context.world != null)
        {
            context.world.popPose();
        }

        /* TODO(1.21.11 render): RenderSystem.enableDepthTest() was removed in 1.21.5; depth testing is
         * now encoded per RenderType via CompareOp on its pipeline. No restore needed here. */
    }

    /**
     * Draw the block state the way the world would draw it.
     *
     * <p>Vanilla's renderBlockAsEntity() draws a baked block model and nothing else, so
     * everything the world puts on top of that model, or instead of it, was silently missing
     * here: water and lava, whose geometry the fluid renderer generates per chunk section;
     * signs, banners, skulls and the end portal, which render as
     * {@link BlockRenderType#INVISIBLE} and are drawn entirely by a block entity renderer;
     * the bell's body, the campfire's food, the lectern's book, which a block entity renderer
     * adds on top of the model; and marker blocks like the barrier, which only ever exist as
     * an item icon. Each of those gets its own path below.</p>
     */
    private void renderBlock(PoseStack matrices, CustomVertexConsumerProvider consumers, int light, int overlay, boolean picking)
    {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = this.form.blockState.get();
        /* 26.3: BlockState.getRenderType() is getRenderShape() (it lives on BlockStateBase). */
        RenderShape type = state.getRenderShape();
        FluidState fluidState = state.getFluidState();

        /* 26.3: Minecraft has no BlockRenderManager to ask any more - geometry now leaves
         * ModelBlockRenderer as quads and fluids as raw vertices. BakedStructure.renderBlock()
         * runs both halves through the same capture a structure uses, so a waterlogged block
         * still gets its water on top of its own model, and the block entity renderers below
         * keep working on top of that. */
        if (type != RenderShape.INVISIBLE || !fluidState.isEmpty())
        {
            BakedStructure.renderBlock(consumers, matrices.last(), this.fluidView.set(state, light), BlockPos.ZERO, state, light);
        }

        if (picking)
        {
            /* Picking stays out of the paths below on purpose: they draw through layers of
             * their own, and a sign's text or an end portal's sides are not even in the
             * entity vertex format the picking shader is compiled for. Such a form gets
             * selected from the outliner instead. */
            return;
        }

        /* 1.21.4+ dropped RenderShape.ENTITYBLOCK_ANIMATED: a chest, a bed or a shulker box
         * has a plain model like anything else, and everything animated about it comes from its
         * block entity renderer - so there is no longer a family to exclude here. */
        if (this.renderBlockEntity(mc, state, matrices, consumers, light, overlay))
        {
            return;
        }

        if (type == RenderShape.INVISIBLE && fluidState.isEmpty())
        {
            /* Barrier, light block, structure void: invisible in the world, but they do have
             * an icon, and a form of one should show something. The item model is centered on
             * the origin, while a block model spans 0..1, hence the half block nudge. */
            ItemStack stack = new ItemStack(state.getBlock());

            if (!stack.isEmpty())
            {
                matrices.pushPose();
                matrices.translate(0.5F, 0.5F, 0.5F);
                ItemFormRenderer.renderItem(stack, ItemDisplayContext.NONE, matrices, consumers, mc.level, light, overlay);
                matrices.popPose();
            }
        }
    }

    /**
     * Run the block state's block entity renderer, keeping the block entity itself around
     * between frames: it is an argument the renderer needs, not state of the form.
     *
     * @return whether there was a renderer to run
     */
    private boolean renderBlockEntity(Minecraft mc, BlockState state, PoseStack matrices, CustomVertexConsumerProvider consumers, int light, int overlay)
    {
        /* 26.3: BlockEntityProvider was renamed EntityBlock, and createBlockEntity -> newBlockEntity
         * (it is handed the pos and state instead of being created empty). */
        if (mc.level == null || !(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock provider))
        {
            return false;
        }

        if (this.blockEntity == null || this.blockEntityState != state)
        {
            this.blockEntity = provider.newBlockEntity(BlockPos.ZERO, state);
            this.blockEntityState = state;
        }

        if (this.blockEntity == null)
        {
            return false;
        }

        if (this.blockEntity.getLevel() != mc.level)
        {
            /* Renderers of blocks that tick or move (the bell, the beacon) read the world off
             * the block entity, and the client's is the only one a form can offer. */
            this.blockEntity.setLevel(mc.level);
        }

        BlockEntityRenderDispatcher manager = mc.getBlockEntityRenderDispatcher();
        BlockEntityRenderer renderer = manager.getRenderer(this.blockEntity);

        if (renderer == null)
        {
            return false;
        }

        /* Not manager.getRenderState(): it refuses anything further than the renderer's render
         * distance from the camera, and a form's block entity always sits at the world origin -
         * a chest form would have stopped opening 64 blocks away from spawn. The state is built
         * by hand instead, and the form's own light replaces the light at that origin. */
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        BlockEntityRenderState renderState = renderer.createRenderState();

        /* 26.3: updateRenderState -> extractRenderState(T, S, partialTick, cameraPos, crumblingOverlay),
         * and the light lives on the state as lightCoords (0-15 per layer, already packed). */
        renderer.extractRenderState(this.blockEntity, renderState, partialTick, mc.gameRenderer.mainCamera().position(), null);
        renderState.lightCoords = light;

        /* Block entity renderers only submit commands since 1.21.2. Inside a collector phase the
         * commands go straight into that collector; otherwise they wait in the BBS queue and are
         * flushed right here - the same path the mob form's entity takes. */
        boolean sofort = consumers.sammler() == null;

        renderer.submit(renderState, matrices, sofort ? QueueDispatch.queue() : consumers.sammler(), QueueDispatch.cameraState());

        if (sofort)
        {
            QueueDispatch.flush();
        }
        consumers.draw();

        return true;
    }
}
