package mchorse.bbs_mod.client.renderer.item;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

    /* The view this entry was baked for. 26.3's SpecialModelRenderer.submit is NOT handed an
     * ItemDisplayContext (pose, collector, light, overlay, glint, colour - that is all), and BBS
     * picks both the form and the transform per view. Vanilla's way through that is
     * minecraft:select on minecraft:display_context: assets/bbs/items/model.json names one
     * minecraft:special per view, each carrying its own "context", so vanilla bakes one instance
     * of this class per view. Keep this field, it is the only place the view survives. */
    private final ItemDisplayContext context;

    public ModelBlockSpecialRenderer(ItemDisplayContext context)
    {
        this.context = context;
    }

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

    @Override
    public void submit(Key key, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, boolean glint, int outlineColor)
    {
        this.render(key, this.context, matrices, queue, light, overlay, glint, outlineColor);
    }

    public record Unbaked(ItemDisplayContext context) implements SpecialModelRenderer.Unbaked<ModelBlockSpecialRenderer.Key>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec((instance) -> instance.group(
            ItemDisplayContext.CODEC.optionalFieldOf("context", ItemDisplayContext.NONE).forGetter(Unbaked::context)
        ).apply(instance, Unbaked::new));

        @Override
        public SpecialModelRenderer<ModelBlockSpecialRenderer.Key> bake(SpecialModelRenderer.BakingContext bakeContext)
        {
            return new ModelBlockSpecialRenderer(this.context);
        }

        @Override
        public MapCodec<? extends SpecialModelRenderer.Unbaked<ModelBlockSpecialRenderer.Key>> type()
        {
            return MAP_CODEC;
        }
    }
}
