package mchorse.bbs_mod.client.renderer.item;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

    /* The view this entry was baked for. 26.3's SpecialModelRenderer.submit is NOT handed an
     * ItemDisplayContext (pose, collector, light, overlay, glint, colour - that is all), and BBS
     * picks both the form and the transform per view. Vanilla's way through that is
     * minecraft:select on minecraft:display_context: assets/bbs/items/gun.json names one
     * minecraft:special per view, each carrying its own "context", so vanilla bakes one instance
     * of this class per view. Keep this field, it is the only place the view survives. */
    private final ItemDisplayContext context;

    public GunSpecialRenderer(ItemDisplayContext context)
    {
        this.context = context;
    }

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
        /* The item model bakes this renderer with no "context" field (see assets/bbs/items/*.json,
         * which follow the reference mod), so the view arrives as NONE. BBS still needs one to pick
         * the form and its transform; GUI is the view that is always defined. */
        if (displayContext == ItemDisplayContext.NONE)
        {
            displayContext = ItemDisplayContext.GUI;
        }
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

    @Override
    public void submit(Key key, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, boolean glint, int outlineColor)
    {
        this.render(key, this.context, matrices, queue, light, overlay, glint, outlineColor);
    }

    public record Unbaked(ItemDisplayContext context) implements SpecialModelRenderer.Unbaked<GunSpecialRenderer.Key>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec((instance) -> instance.group(
            ItemDisplayContext.CODEC.optionalFieldOf("context", ItemDisplayContext.NONE).forGetter(Unbaked::context)
        ).apply(instance, Unbaked::new));

        @Override
        public SpecialModelRenderer<GunSpecialRenderer.Key> bake(SpecialModelRenderer.BakingContext bakeContext)
        {
            return new GunSpecialRenderer(this.context);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked<GunSpecialRenderer.Key>> type()
        {
            return MAP_CODEC;
        }
    }
}
