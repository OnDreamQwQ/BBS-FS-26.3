package mchorse.bbs_mod.client.renderer.item;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormRenderCapture;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import org.joml.Vector3fc;

import java.util.function.Consumer;

import net.minecraft.world.item.Item;
/**
 * Gun item rendering on the 1.21.5+ item-model system: renders the gun's BBS {@link Form}
 * (with the first-person zoom form and the zoom-section editor preview, as the 1.21.1
 * {@code GunItemRenderer} did) by capturing the immediate form pipeline and replaying it
 * into the item command queue — see {@link FormRenderCapture}.
 */
public class GunSpecialRenderer implements SpecialModelRenderer<GunSpecialRenderer.Key>
{
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("BBS/item");

    private boolean contextGapWarned;

    private static int generation;

    /**
     * Per-stack render data plus the GUI cache key — same invalidation rule as
     * {@link ModelBlockSpecialRenderer.Key}: a stable key caches the GUI atlas entry, a per-frame
     * generation while the transform editor is open keeps hotbar edits live.
     */
    public record Key(GunItemRenderer.Item item, int generation)
    {}

    
    public Key extractArgument(ItemStack stack)  /* 26.3 接口名：原 getData */
    {
        GunItemRenderer.Item item = BBSModClient.getGunItemRenderer().get(stack);

        if (item == null)
        {
            return null;
        }

        if (UIModelBlockEditorMenu.isEditing(item.properties))
        {
            /* See ModelBlockSpecialRenderer.getData — the edited entry must not expire mid-edit. */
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

        GunItemRenderer.Item item = key.item();
        GunProperties properties = item.properties;
        Form form = properties.getForm(displayContext);
        Transform transform = properties.getTransform(displayContext);
        boolean zoom = false;

        if (zoom)
        {
            form = properties.getZoomForm();
            transform = properties.zoomTransform;
        }

        /* Preview zoom form */
        if (UIScreen.getCurrentMenu() instanceof UIModelBlockEditorMenu editorMenu && editorMenu.currentSection == editorMenu.sectionZoom)
        {
            form = editorMenu.getGunProperties().getZoomForm();
            transform = editorMenu.getGunProperties().zoomTransform;
        }

        if (form != null)
        {
            item.expiration = 20;

            FormRenderCapture.submitForm(form, transform, item.formEntity, displayContext, matrices, queue, light, overlay);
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

            LOGGER.warn("BBS: {} 未接线 —— 26.3 的 SpecialModelRenderer.submit 不携带 ItemDisplayContext，item 暂不绘制", "GunSpecialRenderer");
        }
    }

    public static class Unbaked implements SpecialModelRenderer.Unbaked<GunSpecialRenderer.Key>
    {
        public static final MapCodec<GunSpecialRenderer.Unbaked> CODEC = MapCodec.unit(new GunSpecialRenderer.Unbaked());

        @Override
        public SpecialModelRenderer<GunSpecialRenderer.Key> bake(SpecialModelRenderer.BakingContext context)
        {
            return new GunSpecialRenderer();
        }

        
        public MapCodec<? extends SpecialModelRenderer.Unbaked<GunSpecialRenderer.Key>> type()  /* 26.3 接口名：原 getCodec */
        {
            return CODEC;
        }
    }
}
