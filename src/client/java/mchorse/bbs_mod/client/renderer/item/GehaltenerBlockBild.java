package mchorse.bbs_mod.client.renderer.item;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.replays.HandAusHotbar;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.BodyPart;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The actual held-form draw, before its own transform, for instance-based viewport picking. */
public final class GehaltenerBlockBild
{
    public record Bild(Replay halter, boolean nebenhand, ItemStack stack, Form form, IEntity entity,
        Matrix4f pose, Matrix3f normal, Matrix4f modelView, Matrix4f projektion, Camera kamera,
        FormRenderType art, int licht, int overlay, float transition, long zeit)
    {}

    private record Hand(String halter, boolean nebenhand) {}
    private static final Map<ModelBlockItemRenderer.Item, WeakReference<ItemStack>> STACKS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Hand, Bild> BILDER = new LinkedHashMap<>();
    private static boolean angemeldet;
    private static Field handProjektion;
    private static Field KAMERA_PROJEKTION;
    private static boolean projektionGewarnt;
    private static Film egoFilm;
    private static IEntity egoEntity;
    private static String egoId;

    public static void merken(ModelBlockItemRenderer.Item item, ItemStack stack)
    {
        STACKS.put(item, new WeakReference<>(stack));
        if (!angemeldet)
        {
            angemeldet = true;
            LevelRenderEvents.START_MAIN.register(context ->
            {
                if (!com.afrobama.blendertransform.ZweitKamera.aktiv() && !BBSRendering.isIrisShadowPass())
                {
                    BILDER.clear();
                }
            });
        }
    }

    public static UIFilmPanel panel()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

        if (dashboard == null || UIScreen.getCurrentMenu() != dashboard)
        {
            return null;
        }

        mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel current = dashboard.getPanels().panel;

        return current instanceof UIFilmPanel panel && panel.getData() != null && panel.canBeSeen() ? panel : null;
    }

    public static ItemStack hand(Replay halter, int tick, boolean nebenhand)
    {
        ItemStack stack = nebenhand ? halter.keyframes.offHand.interpolate(tick, ItemStack.EMPTY)
            : HandAusHotbar.hand(halter.keyframes, tick);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public static void erfassen(ModelBlockItemRenderer.Item item, ItemDisplayContext mode, Form form, FormRenderingContext context)
    {
        UIFilmPanel panel = panel();
        /* Vitrail's replay evaluates the already collected actors again after the first-person
         * hand; recording it put a hidden third-person draw over the visible hand (measured with
         * Somber: 8 of 8 frames ITEM_TP, Alt-click found nothing). The replay guard is moot here
         * because vitrail is not bundled -- see docs/BBS2-RENDER-PORT.md. */
        if (panel == null || GehaltenerBlockPicker.zeichnet() || com.afrobama.blendertransform.ZweitKamera.aktiv()
            || BBSRendering.isIrisShadowPass())
        {
            return;
        }
        boolean ego = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || mode == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean nebenhand = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || mode == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (!ego && mode != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && mode != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
        {
            return;
        }
        Replay halter;

        if (ego)
        {
            IEntity entity = TrackerClientClip.currentEntity;
            if (entity == null)
            {
                return;
            }
            List<Replay> replays = panel.getData().replays.getList();
            if (egoFilm != panel.getData() || egoEntity != entity || egoId == null || panel.getData().replays.getById(egoId) == null
                || panel.getController().getEntities().get(egoId) != entity)
            {
                egoFilm = panel.getData();
                egoEntity = entity;
                egoId = null;
                for (Map.Entry<String, IEntity> entry : panel.getController().getEntities().entrySet())
                {
                    if (entry.getValue() == entity)
                    {
                        egoId = entry.getKey();
                        break;
                    }
                }
            }
            if (egoId == null || panel.getData().replays.getById(egoId) == null)
            {
                return;
            }
            halter = panel.getData().replays.getById(egoId);
        }
        else
        {
            FilmControllerContext film = FilmControllerContext.instance;
            if (!BBSRendering.isRenderingWorld() || film.entities != panel.getController().getEntities()
                || film.entity == null || film.replay == null || film.map != null
                || !enthaelt(film.entity.getForm(), FormUtilsClient.getCurrentForm()))
            {
                return;
            }
            halter = film.replay;
        }

        WeakReference<ItemStack> ref = STACKS.get(item);
        ItemStack stack = ref == null ? null : ref.get();
        if (stack == null || !ItemStack.isSameItemSameComponents(stack, hand(halter, panel.getCursor(), nebenhand)))
        {
            return;
        }
        Matrix4f projektion = ego ? handProjektion() : kameraProjektion(FilmControllerContext.instance.camera);

        /* No projection means no usable matrix for this hand image: skip the frame instead of
         * drawing with a wrong one (a wrong matrix fills the screen with triangles). */
        if (projektion == null)
        {
            return;
        }
        Camera kamera = new Camera();
        kamera.copy(context.camera);
        BILDER.put(new Hand(halter.getId(), nebenhand), new Bild(halter, nebenhand, stack, form, context.entity,
            new Matrix4f(context.stack.last().pose()), new Matrix3f(context.stack.last().normal()),
            new Matrix4f(RenderSystem.getModelViewMatrixCopy()), projektion, kamera, context.type,
            context.light, context.overlay, context.transition, System.nanoTime()));
    }

    public static List<Bild> bilder()
    {
        long jetzt = System.nanoTime();
        List<Bild> bilder = new ArrayList<>();
        for (Bild bild : BILDER.values())
        {
            if (jetzt - bild.zeit < 1_000_000_000L)
            {
                bilder.add(bild);
            }
        }
        return bilder;
    }

    private static boolean enthaelt(Form wurzel, Form gesucht)
    {
        if (wurzel == null || gesucht == null)
        {
            return false;
        }
        if (wurzel == gesucht)
        {
            return true;
        }
        for (BodyPart teil : wurzel.parts.getAllTyped())
        {
            if (enthaelt(teil.getForm(), gesucht))
            {
                return true;
            }
        }
        return false;
    }

    private static Matrix4f handProjektion()
    {
        try
        {
            if (handProjektion == null)
            {
                handProjektion = net.minecraft.client.renderer.GameRenderer.class.getDeclaredField("hudProjection");
                handProjektion.setAccessible(true);
            }
            return ((Projection) handProjektion.get(Minecraft.getInstance().gameRenderer)).getMatrix(new Matrix4f());
        }
        catch (ReflectiveOperationException e)
        {
            warnProjektion("hand", e);

            return null;
        }
    }

    /**
     * 26.3 keeps the camera's {@link Projection} in a private field and no longer exposes the
     * composed matrix, so the film branch reads the very object the world pass rendered with —
     * the same reflective route this file already takes for {@code GameRenderer.hudProjection}.
     * Building a matrix from fov/near/far instead would drop the panoramic and ortho modes.
     */
    private static Matrix4f kameraProjektion(net.minecraft.client.Camera camera)
    {
        try
        {
            if (KAMERA_PROJEKTION == null)
            {
                KAMERA_PROJEKTION = net.minecraft.client.Camera.class.getDeclaredField("projection");
                KAMERA_PROJEKTION.setAccessible(true);
            }
            return ((Projection) KAMERA_PROJEKTION.get(camera)).getMatrix(new Matrix4f());
        }
        catch (ReflectiveOperationException e)
        {
            warnProjektion("film camera", e);

            return null;
        }
    }

    /**
     * 26.3 does not guarantee either projection field; a missing one only means the held block
     * image cannot be positioned this frame, which must not kill the frame. Warn once, then stay
     * quiet — the render thread calls this every frame.
     */
    private static void warnProjektion(String was, ReflectiveOperationException e)
    {
        if (projektionGewarnt)
        {
            return;
        }

        projektionGewarnt = true;
        System.err.println("[BBS] cannot read the actual " + was + " projection for model-block picking ("
            + e + "); the held block image will not be drawn");
    }

    private GehaltenerBlockBild()
    {}
}
