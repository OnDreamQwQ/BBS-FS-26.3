package mchorse.bbs_mod.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.mixin.client.SpecialModelRenderersAccessor;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Zwischenspeicher der Waffen, die als Gegenstand gezeichnet werden, plus der Zeichenweg
 * dafuer.
 *
 * <p>⚠️ 26.2: dieselbe Umstellung wie bei {@link ModelBlockItemRenderer} — der Zeichner
 * haengt am MODELL statt am Gegenstand, {@code BuiltinItemRendererRegistry} ist ersatzlos
 * gestrichen. Die Anbindung an Vanillas Zeichenweg liegt in {@link GunSpecialRenderer},
 * die Anzeigeart steht in {@code assets/bbs/items/gun.json}. Warum der Zwischenspeicher
 * statisch sein MUSS, steht bei {@link ModelBlockItemRenderer}.
 */
public class GunItemRenderer
{
    private static final Map<ItemStack, Item> MAP = new HashMap<>();

    /**
     * Traegt {@link GunSpecialRenderer} unter der Kennung {@code bbs:gun} in Vanillas
     * Sonderzeichner-Tabelle ein. Ersetzt das alte
     * {@code BuiltinItemRendererRegistry.INSTANCE.register(BBSMod.GUN_ITEM, ...)}.
     * Begruendung fuer den Ort und das "genau einmal": siehe
     * {@link ModelBlockItemRenderer#registriereSonderzeichner()}.
     */
    public static void registriereSonderzeichner()
    {
        SpecialModelRenderersAccessor.bbs$getIdMapper().put(
            Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "gun"),
            GunSpecialRenderer.Unbaked.MAP_CODEC
        );
    }

    public static void update()
    {
        Iterator<Item> it = MAP.values().iterator();

        while (it.hasNext())
        {
            Item item = it.next();

            if (item.expiration <= 0)
            {
                it.remove();
            }

            item.expiration -= 1;
            item.properties.update(item.formEntity);
            item.formEntity.update();
        }
    }

    /**
     * War {@code render(ItemStack, ItemDisplayContext, ...)}. Wie beim Modell-Block reicht
     * 26.2 den Gegenstands-Stapel nicht mehr durch (das Auslesen sitzt in
     * {@code SpecialModelRenderer.extractArgument}) und die Anzeigeart auch nicht — die
     * kommt aus der Modell-Beschreibung ueber {@link GunSpecialRenderer} herein.
     *
     * <p>⚠️ Die Anzeigeart traegt hier MEHR als nur die Formwahl: {@code mode.firstPerson()}
     * entscheidet, ob die Zielfernrohr-Form gezeigt wird. Steht in der Modell-Beschreibung
     * die falsche Anzeigeart, zoomt die Waffe still nicht mehr.
     */
    public static void submit(Item item, ItemDisplayContext mode, PoseStack matrices, SubmitNodeCollector sammler, int light, int overlay)
    {
        GunProperties properties = item.properties;
        Form form = properties.getForm(mode);
        Transform transform = properties.getTransform(mode);
        boolean zoom = mode.firstPerson() && BBSModClient.getGunZoom() != null && properties.getZoomForm() != null;

        /* TEMP(debug) [BBS-ITEM]: the gun path is silent when a form is missing. */
        if (mchorse.bbs_mod.forms.ItemProbe.einmal("gun-entry-" + mode + "-" + (form == null ? "none" : form.getClass().getSimpleName())))
        {
            mchorse.bbs_mod.forms.ItemProbe.zeile("entry src=gun ctx=" + mode + " sammler=" + (sammler == null ? "null" : "non-null")
                + " form=" + (form == null ? "none" : form.getClass().getSimpleName()));
        }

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

        if (form == null)
        {
            if (mchorse.bbs_mod.forms.ItemProbe.einmal("gun-skip-" + mode))
            {
                mchorse.bbs_mod.forms.ItemProbe.zeile("skipped reason=no-form src=gun ctx=" + mode);
            }

            return;
        }

        if (form != null)
        {
            item.expiration = 20;

            matrices.pushPose();
            matrices.translate(0.5F, 0F, 0.5F);
            MatrixStackUtils.applyTransform(matrices, transform);

            /* 26.2: der Tiefentest ist kein Schalter mehr, er steckt in der Pipeline des
             * jeweiligen Draws. Die Form zeichnet ueber ModelVAOPipeline, deren
             * DepthStencilState den Test anhat und Tiefe schreibt — das enableDepthTest()
             * davor entfaellt damit ersatzlos. Das disableDepthTest() danach ebenso: es
             * schloss nur den globalen Schalter fuer die folgenden Draws, und der GUI-Raum,
             * in den das Item sonst zeichnet, hat ohnehin keine Tiefe mehr. */
            /* ⚠️ Bewusste Abweichung von ref: die meldet in der GUI-/Gegenstandsphase gar keinen
             * Sammler an (nur BBSModClient.java:555/584 im Weltdurchgang), ihre item-Form reicht
             * aber ueber {@code consumers.sammler()} ein (ItemFormRenderer.java:67) — im GUI-Zweig
             * also gegen {@code pflicht()}. Hier wird der Sammler dieses Gegenstands-Zuges
             * angemeldet, damit jede Form (Item-, Modell-, Mob-Form) ihn erbt: die Gegenstands-
             * Auftraege landen dann in dem Durchgang, der sie auch ausfuehrt, statt im globalen
             * Weltspeicher (QueueDispatch), den in der GUI niemand mehr leert. */
            final Form einzureichende = form;

            if (sammler != null && mchorse.bbs_mod.forms.FormSammler.darfZeichnen(sammler, einzureichende, matrices.last().pose()))
            {
                SubmitNodeCollector previousQueue = QueueDispatch.pushQueue(sammler);

                try
                {
                    mchorse.bbs_mod.forms.FormSammler.mitSammler(sammler, () -> FormUtilsClient.render(einzureichende, new FormRenderingContext()
                        .set(FormRenderType.fromModelMode(mode), item.formEntity, matrices, light, overlay, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))
                        .camera(Minecraft.getInstance().gameRenderer.mainCamera())));
                }
                finally
                {
                    QueueDispatch.popQueue(previousQueue);
                }
            }
            else
            {
                FormUtilsClient.render(form, new FormRenderingContext()
                    .set(FormRenderType.fromModelMode(mode), item.formEntity, matrices, light, overlay, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false))
                    .camera(Minecraft.getInstance().gameRenderer.mainCamera()));
            }

            matrices.popPose();
        }
    }

    public static Item get(ItemStack stack)
    {
        if (stack == null || stack.getItem() != BBSMod.GUN_ITEM)
        {
            return null;
        }

        if (MAP.containsKey(stack))
        {
            return MAP.get(stack);
        }

        Item item = new Item(GunProperties.get(stack));

        MAP.put(stack, item);

        return item;
    }

    public static class Item
    {
        public GunProperties properties;
        public IEntity formEntity;
        public int expiration = 20;

        public Item(GunProperties properties)
        {
            this.properties = properties;
            this.formEntity = new StubEntity(Minecraft.getInstance().level);
        }
    }
}
