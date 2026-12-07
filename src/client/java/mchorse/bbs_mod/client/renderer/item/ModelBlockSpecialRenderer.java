package mchorse.bbs_mod.client.renderer.item;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.forms.FormRenderCapture;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import org.joml.Vector3fc;

import java.util.function.Consumer;

import net.minecraft.client.model.Model;
import net.minecraft.world.item.Item;
/**
 * Model-block item rendering on the 1.21.5+ item-model system: renders the block's BBS
 * {@link Form} (as the 1.21.1 {@code ModelBlockItemRenderer} did) by capturing the immediate
 * form pipeline and replaying it into the item command queue — see {@link FormRenderCapture}.
 */
public class ModelBlockSpecialRenderer implements SpecialModelRenderer<ModelBlockSpecialRenderer.Key>
{
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("BBS/item");

    private boolean contextGapWarned;

    private static int generation;

    /**
     * The per-stack render data plus the GUI cache key. Vanilla stores whatever {@link #getData}
     * returns in the item render state's model key, and the 1.21.6+ GUI re-renders a cached item
     * atlas entry only when that key changes — the record's equality IS the invalidation rule.
     * Outside the editor the generation is 0 and the key is stable (atlas caching works as for any
     * item); while the transform editor is open on this item's properties every lookup mints a
     * fresh generation, so the hotbar re-renders each frame and edits show live.
     */
    public record Key(ModelBlockItemRenderer.Item item, int generation)
    {}

    
    public Key extractArgument(ItemStack stack)  /* 26.3 接口名：原 getData */
    {
        ModelBlockItemRenderer.Item item = BBSModClient.getModelBlockItemRenderer().get(stack);

        if (item == null)
        {
            return null;
        }

        if (UIModelBlockEditorMenu.isEditing(item.entity.getProperties()))
        {
            /* Keep the entry alive while it is being edited: with the GUI atlas re-rendering every
             * frame the render() call refreshes expiration anyway, but an item that is briefly not
             * drawn (menu covering the hotbar slot, etc.) must not expire mid-edit — the menu holds
             * a reference to THESE properties, and a respawned entry would re-read the stale NBT. */
            item.expiration = 20;

            return new Key(item, ++generation);
        }

        return new Key(item, 0);
    }

    
    public void render(Key key, ItemDisplayContext displayContext, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, boolean glint, int outlineColor)
    {
        if (key == null)
        {
            return;
        }

        ModelBlockItemRenderer.Item item = key.item();
        ModelProperties properties = item.entity.getProperties();
        Form form = properties.getForm(displayContext);

        if (form != null)
        {
            item.expiration = 20;

            FormRenderCapture.submitForm(form, properties.getTransform(displayContext), item.formEntity, displayContext, matrices, queue, light, overlay);
        }
    }

    
    public void getExtents(Consumer<Vector3fc> consumer)  /* 26.3 接口名：原 collectVertices */
    {
        FormRenderCapture.collectItemBounds(consumer);
    }

    /**
     * 26.3 的 {@code SpecialModelRenderer.submit} 签名里没有 {@code ItemDisplayContext}
     * （旧 render(Key, ItemDisplayContext, ...) 的第二个参数没了）。上下文现在只存在于
     * {@code ItemStackRenderState.displayContext}（包私有），没有传到 renderer 里来。
     *
     * <p>本类的 form/transform 都按 context 分支取值，这里若猜一个默认值硬画，
     * 就是"静默错渲染"（GUI 里画成手持形态之类），比不画更难查。所以 submit 目前
     * 只把缺口显式记录一次，不做猜测。</p>
     *
     * TODO(26.3): 上下文取到后改为
     * {@code render(key, context, matrices, queue, light, overlay, glint, outlineColor);}
     */
    @Override
    public void submit(Key key, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, boolean glint, int outlineColor)
    {
        if (!this.contextGapWarned)
        {
            this.contextGapWarned = true;

            LOGGER.warn("BBS: {} 未接线 —— 26.3 的 SpecialModelRenderer.submit 不携带 ItemDisplayContext，item 暂不绘制", "ModelBlockSpecialRenderer");
        }
    }

    public static class Unbaked implements SpecialModelRenderer.Unbaked<ModelBlockSpecialRenderer.Key>
    {
        public static final MapCodec<ModelBlockSpecialRenderer.Unbaked> CODEC = MapCodec.unit(new ModelBlockSpecialRenderer.Unbaked());

        @Override
        public SpecialModelRenderer<ModelBlockSpecialRenderer.Key> bake(SpecialModelRenderer.BakingContext context)
        {
            return new ModelBlockSpecialRenderer();
        }

        
        public MapCodec<? extends SpecialModelRenderer.Unbaked<ModelBlockSpecialRenderer.Key>> type()  /* 26.3 接口名：原 getCodec */
        {
            return CODEC;
        }
    }
}
