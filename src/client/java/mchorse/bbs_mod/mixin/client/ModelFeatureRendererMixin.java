package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.forms.renderers.mob.MobPoseApplier;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Applies a mob form's pose at the one moment vanilla actually draws its model.
 *
 * <p>26.3 splits entity drawing into submit and draw: the renderer only fills a render state and
 * submits the model into a collector, and {@code ModelFeatureRenderer.prepareModel} later calls
 * {@code Model.setupAnim(state)} followed by {@code Model.renderToBuffer(...)} — possibly after
 * the submitting BBS form has long returned, and interleaved with other entities. The mob pose
 * therefore cannot be a static field set around the submit. It travels on the render state (see
 * {@link MobRenderContext}), and this hook applies it right after {@code setupAnim} has written
 * vanilla's angles, restores the shared model parts right after the vertices were written, and
 * publishes the context for the pick-light mixin in between.</p>
 */
@Mixin(ModelFeatureRenderer.class)
public class ModelFeatureRendererMixin
{
    @WrapOperation(
        method = "prepareModel",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
        )
    )
    private void bbs$renderWithMobPose(
        Model<?> model, PoseStack poseStack, VertexConsumer consumer, int light, int overlay, int color,
        Operation<Void> original, @Local(argsOnly = true) ModelFeatureRenderer.Submit<?> submit
    )
    {
        MobRenderContext context = submit.state() instanceof EntityRenderState state ? MobRenderContext.of(state) : null;

        if (context == null || !context.matches(model))
        {
            original.call(model, poseStack, consumer, light, overlay, color);

            return;
        }

        /* Model parts belong to the shared vanilla model, so the pose is added on top of what
         * setupAnim just wrote and every touched part is put back before the next draw. */
        Map<ModelPart, Transform> saved = new IdentityHashMap<>();

        MobPoseApplier.apply(context.getRig(), context.getPose(), saved);
        MobRenderContext.push(context);

        try
        {
            original.call(model, poseStack, consumer, light, overlay, color);
        }
        finally
        {
            MobRenderContext.pop();
            MobPoseApplier.restore(saved);
        }
    }
}
