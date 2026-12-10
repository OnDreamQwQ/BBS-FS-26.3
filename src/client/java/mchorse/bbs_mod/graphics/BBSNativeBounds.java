/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.graphics.BBSNativeDraw;
import mchorse.bbs_mod.graphics.DelegatingVertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class BBSNativeBounds {
    public static void collect(PoseStack pose, Matrix4fc view, BiConsumer<PoseStack, SubmitNodeCollector> submit, BBSNativeDraw.Settings settings, Consumer<Vector3fc> output) {
        final BoundsCollection collection = new BoundsCollection(view, output);
        PoseStack stack = new PoseStack();
        stack.last().set(pose.last());
        try (BBSNativeDraw.Scope scope = settings.scope() == null ? null : settings.scope().get();){
            submit.accept(stack, (SubmitNodeCollector)new SubmitNodeStorage(){

                public SubmitNodeCollection order(int order) {
                    return collection;
                }
            });
        }
    }

    private BBSNativeBounds() {
    }

    private static final class BoundsCollection
    extends SubmitNodeCollection {
        private final VertexConsumer vertices;

        private BoundsCollection(final Matrix4fc view, final Consumer<Vector3fc> output) {
            super(false, new TranslucentFeatureRenderPhase());
            this.vertices = new DelegatingVertexConsumer(this, null){
                private final Vector3f position;
                {
                    Objects.requireNonNull(this$0);
                    super(consumer);
                    this.position = new Vector3f();
                }

                @Override
                public VertexConsumer addVertex(float x, float y, float z) {
                    output.accept(this.position.set(x, y, z).mulPosition(view));
                    return this;
                }
            };
        }

        /*
         * WARNING - Removed try catching itself - possible behaviour change.
         */
        public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int color, UvMapping mapping, int outline) {
            MobRenderContext context = MobRenderContext.current();
            try {
                model.setupAnim(state);
                if (context != null) {
                    context.applyPose(model, state);
                }
                model.renderToBuffer(pose, this.vertices, light, overlay, color);
            }
            finally {
                if (context != null) {
                    context.restorePose();
                }
            }
        }

        public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {
            for (BlockStateModelPart part : parts) {
                this.quads(pose, part.getQuads(null));
                for (Direction direction : Direction.values()) {
                    this.quads(pose, part.getQuads(direction));
                }
            }
        }

        public void submitItem(PoseStack pose, ItemDisplayContext displayContext, int light, int overlay, int outline, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil) {
            this.quads(pose, quads.all());
        }

        public void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
            renderer.render(pose.last(), this.vertices);
        }

        private void quads(PoseStack pose, List<BakedQuad> quads) {
            for (BakedQuad quad : quads) {
                for (int i = 0; i < 4; ++i) {
                    Vector3fc point = quad.position(i);
                    this.vertices.addVertex(pose.last(), point.x(), point.y(), point.z());
                }
            }
        }
    }
}

