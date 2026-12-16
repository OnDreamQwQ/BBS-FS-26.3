package mchorse.bbs_mod;

import net.minecraft.client.multiplayer.ClientPacketListener;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.entity.Entity;
import mchorse.bbs_mod.utils.BBSKeys;
import net.minecraft.world.item.ItemStack;

import mchorse.bbs_mod.api.client.editor.TrackCategories;
import mchorse.bbs_mod.api.client.events.RegisterTrackCategoriesEvent;

import mchorse.bbs_mod.api.client.events.RegisterFilmToolsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterReplayActionsEvent;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.audio.MinecraftSoundCapture;
import mchorse.bbs_mod.audio.SoundManager;
import mchorse.bbs_mod.actions.types.PlayerActionState;
import mchorse.bbs_mod.blocks.ModelBlock;
import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.camera.clips.ClipFactoryData;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClientClip;
import mchorse.bbs_mod.camera.clips.misc.TrackerClientClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClientClip;
import mchorse.bbs_mod.fonts.FontManager;
import mchorse.bbs_mod.video.VideoManager;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.client.BBSPipelineCache;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.RenderPipelinesAccess;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.ItemModelsAccess;
import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import mchorse.bbs_mod.client.renderer.ModelBlockEntityRenderer;
import mchorse.bbs_mod.client.renderer.ThirdPersonItemUse;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.client.renderer.entity.ActorEntityRenderer;
import mchorse.bbs_mod.client.renderer.entity.GunProjectileEntityRenderer;
import mchorse.bbs_mod.client.renderer.item.GunItemRenderer;
import mchorse.bbs_mod.client.renderer.item.GunSpecialRenderer;
import mchorse.bbs_mod.client.renderer.item.ModelBlockItemRenderer;
import mchorse.bbs_mod.client.renderer.item.ModelBlockSpecialRenderer;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.client.events.BBSClientReadyEvent;
import mchorse.bbs_mod.api.client.events.RegisterClientSettingsEvent;
import mchorse.bbs_mod.api.client.events.RegisterClipPanelsEvent;
import mchorse.bbs_mod.api.client.events.RegisterClipRenderersEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormSectionsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFrameOverlaysEvent;
import mchorse.bbs_mod.ui.film.FrameOverlays;
import mchorse.bbs_mod.api.client.events.RegisterImportersEvent;
import mchorse.bbs_mod.api.client.events.RegisterKeybindsEvent;
import mchorse.bbs_mod.api.client.events.RegisterModelLoadersEvent;
import mchorse.bbs_mod.api.client.events.RegisterPreviewOverlaysEvent;
import mchorse.bbs_mod.api.client.events.RegisterTrackStylesEvent;
import mchorse.bbs_mod.film.replays.tracks.TrackStyle;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.ui.film.clips.renderer.UIClipRenderers;
import mchorse.bbs_mod.api.client.events.RegisterFormEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormRenderersEvent;
import mchorse.bbs_mod.api.client.events.RegisterKeyframeEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterValueWidgetsEvent;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.particles.vanilla.VanillaParticlePreview;
import mchorse.bbs_mod.settings.ui.UIValueMap;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframeFactory;
import mchorse.bbs_mod.api.client.events.RegisterL10nEvent;
import mchorse.bbs_mod.film.Films;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.WorldVideoExportSession;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.QueueDispatch;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.structure.BakedStructure;
import mchorse.bbs_mod.forms.structure.StructureSelection;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.graphics.FramebufferManager;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.items.GunZoom;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.particles.ParticleManager;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.resources.packs.URLError;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.resources.packs.URLRepository;
import mchorse.bbs_mod.resources.packs.URLSourcePack;
import mchorse.bbs_mod.resources.packs.URLTextureErrorCallback;
import mchorse.bbs_mod.selectors.EntitySelectors;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.DashboardWarmup;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.ui.morphing.UIMorphingPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.ui.utils.keys.KeybindSettings;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.colors.Color;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.PackType;
import mchorse.bbs_mod.cubic.jem.VanillaRigs;
import mchorse.bbs_mod.utils.resources.CemSourcePack;
import mchorse.bbs_mod.utils.resources.MinecraftSourcePack;
import mchorse.bbs_mod.utils.resources.PlayerSkinSourcePack;
import mchorse.bbs_mod.utils.resources.PlayerSkins;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.InvalidateRenderStateCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import mchorse.bbs_mod.data.GameRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.Camera;
import mchorse.bbs_mod.client.renderer.Tesselator;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.KeyMapping;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.Collections;
import java.util.List;

import net.minecraft.world.item.Item;
import org.lwjgl.glfw.GLFW;
public class BBSModClient implements ClientModInitializer
{
    private static TextureManager textures;
    private static FramebufferManager framebuffers;
    private static SoundManager sounds;
    private static VideoManager videos;
    private static FontManager fonts;
    private static L10n l10n;

    private static ModelManager models;
    private static FormCategories formCategories;
    private static ScreenshotRecorder screenshotRecorder;
    private static VideoRecorder videoRecorder;
    private static final MinecraftSoundCapture minecraftSoundCapture = new MinecraftSoundCapture();
    private static EntitySelectors selectors;

    private static ParticleManager particles;

    private static KeyMapping keyDashboard;
    private static KeyMapping keyItemEditor;
    private static KeyMapping keyPlayFilm;
    private static KeyMapping keyPauseFilm;
    private static KeyMapping keyRecordReplay;
    private static KeyMapping keyRecordVideo;
    private static KeyMapping keyPlayFilmAndRecord;
    private static KeyMapping keyOpenReplays;
    private static KeyMapping keyOpenMorphing;
    private static KeyMapping keyDemorph;
    private static KeyMapping keyTeleport;
    private static KeyMapping keyZoom;

    /* 26.3 makes key categories registered records: the constructor only creates a value, while
     * Category.register puts it in the vanilla sort order and gives it a label. An unregistered
     * category is not just unsorted - the controls screen has no entry for it and the binds fall
     * back to raw ids, which is what "key.keyboard.xxx" rows come from. Register exactly once. */
    private static final KeyMapping.Category KEY_CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "main"));

    private static UIDashboard dashboard;

    private static CameraController cameraController = new CameraController();
    private static ModelBlockItemRenderer modelBlockItemRenderer = new ModelBlockItemRenderer();
    private static GunItemRenderer gunItemRenderer = new GunItemRenderer();

    public static ModelBlockItemRenderer getModelBlockItemRenderer()
    {
        return modelBlockItemRenderer;
    }

    public static GunItemRenderer getGunItemRenderer()
    {
        return gunItemRenderer;
    }
    private static Films films;
    private static GunZoom gunZoom;

    private static final WorldVideoExportSession worldExportSession = new WorldVideoExportSession();

    private static float originalFramebufferScale;
    private static boolean customGUIScale;

    /** The OptiFine CEM models of the installed resource packs; null until the client has started. */
    private static CemSourcePack cemSourcePack;

    /** Minecraft's own textures; null until the client has started. */
    private static MinecraftSourcePack minecraftSourcePack;

    public static CemSourcePack getCemSourcePack()
    {
        return cemSourcePack;
    }

    /**
     * Read the resource packs again and drop everything built on what they said before. A pack going
     * on or off changes which models and textures exist, and nothing else would notice: the watchdog
     * watches BBS's own folder, and a link a pack serves has no file behind it to watch.
     */
    private static void reloadFromResourcePacks()
    {
        VanillaParticlePreview.clearCache();

        /* The first reload runs before the client has started; both packs index themselves when made. */
        if (cemSourcePack == null)
        {
            return;
        }

        minecraftSourcePack.setupPaths();
        cemSourcePack.reindex();
        VanillaRigs.clear();

        getModels().forgetFolder(CemSourcePack.NAME + "/");
        getFormCategories().setup();
    }

    public static TextureManager getTextures()
    {
        return textures;
    }

    public static FramebufferManager getFramebuffers()
    {
        return framebuffers;
    }

    public static SoundManager getSounds()
    {
        return sounds;
    }

    public static VideoManager getVideos()
    {
        return videos;
    }

    public static FontManager getFonts()
    {
        return fonts;
    }

    public static L10n getL10n()
    {
        return l10n;
    }

    public static ModelManager getModels()
    {
        return models;
    }

    public static FormCategories getFormCategories()
    {
        return formCategories;
    }

    public static ScreenshotRecorder getScreenshotRecorder()
    {
        return screenshotRecorder;
    }

    public static VideoRecorder getVideoRecorder()
    {
        return videoRecorder;
    }

    public static MinecraftSoundCapture getMinecraftSoundCapture()
    {
        return minecraftSoundCapture;
    }

    public static EntitySelectors getSelectors()
    {
        return selectors;
    }

    public static ParticleManager getParticles()
    {
        return particles;
    }

    public static CameraController getCameraController()
    {
        return cameraController;
    }

    public static Films getFilms()
    {
        return films;
    }

    public static GunZoom getGunZoom()
    {
        return gunZoom;
    }

    public static KeyMapping getKeyZoom()
    {
        return keyZoom;
    }

    public static KeyMapping getKeyRecordVideo()
    {
        return keyRecordVideo;
    }

    public static boolean isVideoExportDelayPending()
    {
        return worldExportSession.isWarmingUp();
    }

    public static long getVideoExportDelayRemainingMs()
    {
        return worldExportSession.getWarmupRemainingMs();
    }

    /** Returns the dashboard without creating it. Used to avoid creating UI when handling keys (e.g. F6) before user has opened BBS. */
    public static UIDashboard getDashboardIfCreated()
    {
        if (dashboard != null)
        {
            dashboard.finishBuilding();
        }

        return dashboard;
    }

    public static UIDashboard getDashboard()
    {
        UIDashboard dashboard = getUnfinishedDashboard();

        dashboard.finishBuilding();

        return dashboard;
    }

    /**
     * The dashboard, created if it wasn't there, but not necessarily built in full.
     *
     * <p>Only {@link DashboardWarmup}, which is what finishes it a step at a time, has any
     * business with a half built dashboard — everybody else wants {@link #getDashboard()}.</p>
     */
    public static UIDashboard getUnfinishedDashboard()
    {
        if (dashboard == null)
        {
            dashboard = new UIDashboard();
        }

        return dashboard;
    }

    /**
     * Whether BBS's UI is on screen right now, i.e. whether the ui_scale setting
     * should drive the window's scale factor (see WindowMixin).
     */
    public static void setCustomGUIScale(boolean enabled)
    {
        customGUIScale = enabled;
    }

    /**
     * GUI scale that should be forced upon the window, or 0 to leave
     * Minecraft's own scale in charge (BBS UI closed, or ui_scale is 0).
     */
    public static float getCustomGUIScale()
    {
        return customGUIScale ? BBSSettings.userIntefaceScale.get() : 0F;
    }

    /**
     * The scale at which GUI is being rendered right now (GUI pixels to
     * framebuffer pixels). Unlike the ui_scale setting itself, this is always
     * the actual applied value, including the "0 = Minecraft's scale" mode.
     *
     * <p>Not {@code Window.getScaleFactor()}: 1.21.5 turned that back into an {@code int}, and BBS's
     * scale is a float. The window keeps the rounded value for its own bookkeeping while the fractional
     * one drives the scaled size, the GUI projection and the scissor (WindowMixin / GuiRendererMixin),
     * so this is the number everything that maps GUI units to pixels has to ask for.</p>
     */
    public static float getGUIScale()
    {
        Window window = Minecraft.getInstance().getWindow();
        float custom = getCustomGUIScale();

        if (custom > 0F)
        {
            return clampGUIScale(custom, window.getWidth(), window.getHeight());
        }

        return window.getGuiScale();
    }

    /**
     * Keep a requested scale usable: at least half a framebuffer pixel per GUI pixel, and never so
     * large that fewer than 320x240 GUI pixels are left on screen — the same lower bound vanilla's
     * {@code calculateScaleFactor} enforces, just not rounded to a whole step.
     */
    public static float clampGUIScale(float scale, int framebufferWidth, int framebufferHeight)
    {
        float max = Math.max(1F, Math.min(framebufferWidth / 320F, framebufferHeight / 240F));

        return Math.min(Math.max(scale, 0.5F), max);
    }

    public static float getOriginalFramebufferScale()
    {
        return Math.max(originalFramebufferScale, 1);
    }

    public static ModelProperties getItemStackProperties(ItemStack stack)
    {
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);

        if (item != null)
        {
            return item.entity.getProperties();
        }

        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (gunItem != null)
        {
            return gunItem.properties;
        }

        return null;
    }

    public static void onEndKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo info)
    {
        if (action != BBSKeys.GLFW.GLFW_PRESS)
        {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;

        if (player == null || Minecraft.getInstance().gui.screen() != null)
        {
            return;
        }

        Morph morph = Morph.getMorph(player);

        /* Animation state trigger */
        if (morph != null && morph.getForm() != null && morph.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MORPH);
            form.playState(state);
        }))
            return;

        /* Animation state trigger for items*/
        ModelProperties main = getItemStackProperties(player.getItemInHand(InteractionHand.MAIN_HAND));
        ModelProperties offhand = getItemStackProperties(player.getItemInHand(InteractionHand.OFF_HAND));

        if (main != null && main.getForm() != null && main.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_MAIN_HAND_ITEM);
            form.playState(state);
        }))
            return;

        if (offhand != null && offhand.getForm() != null && offhand.getForm().findState(key, (form, state) ->
        {
            ClientNetwork.sendFormTrigger(state.id.get(), ServerNetwork.STATE_TRIGGER_OFF_HAND_ITEM);
            form.playState(state);
        }))
            return;

        /* Change form based on the hotkey */
        for (Form form : BBSModClient.getFormCategories().getRecentForms().getCategories().get(0).getForms())
        {
            if (form.hotkey.get() == key)
            {
                ClientNetwork.sendPlayerForm(form);

                return;
            }
        }

        for (UserFormCategory category : BBSModClient.getFormCategories().getUserForms().categories)
        {
            for (Form form : category.getForms())
            {
                if (form.hotkey.get() == key)
                {
                    ClientNetwork.sendPlayerForm(form);

                    return;
                }
            }
        }
    }

    /** True once the one-shot texture-format probe ran (see the END_CLIENT_TICK handler). */
    private static boolean textureFormatsProbed;

    @Override
    public void onInitializeClient()
    {
        /* Before anything can draw: register our own render pipelines with the vanilla registry so
         * the shader-manager reload compiles them. See BBSShaders.setup() - a pipeline built lazily
         * on first draw is never in the cache and blows up in PreparedRenderType.draw. */
        BBSShaders.setup();

        /* Film replays record the actor's swing progress; the client resolves it in
         * PlayerActionState while MCEntity lives in the main source set. */
        mchorse.bbs_mod.forms.entities.MCEntity.setSwingProgressResolver(PlayerActionState::swingProgress);

        /* The client's own registries, for the vanilla codecs BBS serializes data with (see
         * GameRegistries). Taken from the play connection, and NOT interchangeable with an
         * integrated server's: the client builds its own copy of the dynamic registries, so a
         * stack held by the client player is owned by this set and refuses to be written down
         * with the server's. Registered before the common (server) source, so on the client this
         * is what answers whenever the calling thread doesn't settle it. */
        GameRegistries.addPreferredSource(new GameRegistries.Source()
        {
            @Override
            public HolderLookup.Provider lookup()
            {
                ClientPacketListener handler = Minecraft.getInstance().getConnection();

                return handler == null ? null : handler.registryAccess();
            }

            @Override
            public boolean isOwnThread()
            {
                return Minecraft.getInstance().isSameThread();
            }
        });

        /* Every resource reload: the pack list changed, or the user pressed F3+T. It fires before the
         * client has started too, which reloadFromResourcePacks sits out. */
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener()
        {
            @Override
            public Identifier getFabricId()
            {
                return Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "resource_pack_models");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager)
            {
                reloadFromResourcePacks();

                /* Layers created before this reload point at the previous pipeline cache; the reload
                 * rebuilds that cache and drops anything that failed to compile, which turns a stale
                 * layer into a hard "Failed to find or load pipeline" at draw time. */
                mchorse.bbs_mod.client.BBSShaders.invalidateAfterResourceReload();

                /* 26.3 dropped LevelRenderer#loadEntityOutlinePostProcessor (the outline target is
                 * built in the constructor and the post chain is resolved by id at execute time), so
                 * there is no shader-load callback left to hang the buffer rebuild on. The resource
                 * reload is the closest thing that still happens right after shaders/textures exist
                 * and after F3+T, which is what the old hook covered. */
                try
                {
                    BBSRendering.resizeExtraFramebuffers();
                }
                catch (Exception e)
                {
                    e.printStackTrace(); /* explicit: a silent failure here leaves stale framebuffer sizes */
                }
            }
        });

        /* The client half of the addons, picked up before anything client side is posted. Their
         * common half is registered by BBSMod, from the "bbs-addon" entrypoint. */
        FabricLoader.getInstance()
            .getEntrypointContainers("bbs-client-addon", BBSAddonMod.class)
            .forEach((container) ->
            {
                BBSMod.events.register(container.getEntrypoint());
            });

        AssetProvider provider = BBSMod.getProvider();

        textures = new TextureManager(provider);
        framebuffers = new FramebufferManager();
        sounds = new SoundManager(provider);
        videos = new VideoManager();
        fonts = new FontManager();
        l10n = new L10n();
        l10n.register((lang) -> Collections.singletonList(Link.assets("strings/" + lang + ".json")));

        /* Addons add their own language files here, so the event goes out before the load and not
         * after it — otherwise every addon label would show its raw key until the next language
         * switch, or every addon would have to reload the whole thing a second time. */
        BBSMod.events.post(new RegisterL10nEvent(l10n));

        l10n.reload();

        File parentFile = BBSMod.getSettingsFolder().getParentFile();

        particles = new ParticleManager(() -> new File(BBSMod.getAssetsFolder(), "particles"));

        /* Both of these are read by the objects made right below, and both lists are rebuilt
         * on every asset reload — so the moment to add to them is before the first build. */
        BBSMod.events.post(new RegisterModelLoadersEvent());
        BBSMod.events.post(new RegisterFormSectionsEvent());

        models = new ModelManager(provider);
        formCategories = new FormCategories();
        screenshotRecorder = new ScreenshotRecorder(new File(parentFile, "screenshots"));
        videoRecorder = new VideoRecorder();
        selectors = new EntitySelectors();
        selectors.read();
        films = new Films();

        BBSResources.init();

        /* While the dashboard is open or a model block is held, model blocks
         * are targetable as at least a full cube even with a tiny hitbox. */
        ModelBlock.editingCheck = () ->
        {
            if (UIScreen.getCurrentMenu() instanceof UIDashboard)
            {
                return true;
            }

            Minecraft mc = Minecraft.getInstance();

            return mc.player != null && mc.player.getMainHandItem().getItem() == BBSMod.MODEL_BLOCK_ITEM;
        };

        URLRepository repository = new URLRepository(new File(parentFile, "url_cache"));

        provider.register(new URLSourcePack("http", repository));
        provider.register(new URLSourcePack("https", repository));

        PlayerSkins.init(new File(parentFile, "skin_cache"));

        provider.register(new PlayerSkinSourcePack());

        BBSMod.events.post(new RegisterTrackCategoriesEvent());
        TrackCategories.finishRegistration();

        KeybindSettings.registerClasses();

        BBSMod.events.post(new RegisterKeybindsEvent());

        BBSMod.setupConfig(Icons.KEY_CAP, "keybinds", new File(BBSMod.getSettingsFolder(), "keybinds.json"), KeybindSettings::register);

        BBSMod.events.post(new RegisterClientSettingsEvent());

        BBSSettings.language.postCallback((v, f) -> reloadLanguage(getLanguageKey()));
        BBSSettings.userIntefaceScale.postCallback((v, f) ->
        {
            Minecraft mc = Minecraft.getInstance();

            if (mc.gui.screen() instanceof UIScreen)
            {
                mc.resizeGui();
            }
        });
        BBSSettings.editorSeconds.postCallback((v, f) ->
        {
            if (dashboard != null && dashboard.getPanels().panel instanceof UIFilmPanel panel)
            {
                panel.fillData();
            }
        });

        BBSSettings.taskbarSide.postCallback((v, f) ->
        {
            if (dashboard != null)
            {
                dashboard.getPanels().setSide(UIDashboardPanels.getSettingsSide());
            }
        });

        BBSSettings.taskbarSide.modes(UIDashboardPanels.getSideLabels());

        BBSSettings.keystrokeMode.modes(
            UIKeys.ENGINE_KEYSTROKES_POSITION_AUTO,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_LEFT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_BOTTOM_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_RIGHT,
            UIKeys.ENGINE_KEYSTROKES_POSITION_TOP_LEFT
        );

        BBSSettings.rotate3dSphereMode.modes(
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_TRACKBALL,
            UIKeys.ENGINE_ROTATE_3D_SPHERE_MODE_ARCBALL
        );

        BBSSettings.translateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_SCREEN,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.scaleHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_ALL,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        BBSSettings.rotateHotkeyOrder
            .labels(
                UIKeys.TRANSFORMS_TARGET_VIEW,
                UIKeys.TRANSFORMS_TARGET_SPHERE,
                IKey.constant("X"),
                IKey.constant("Y"),
                IKey.constant("Z")
            )
            .colors(0, 0, Colors.A100 | Colors.RED, Colors.A100 | Colors.GREEN, Colors.A100 | Colors.BLUE);

        UIKeys.C_KEYBIND_CATGORIES.load(KeyCombo.getCategoryKeys());
        UIKeys.C_KEYBIND_CATGORIES_TOOLTIP.load(KeyCombo.getCategoryKeys());

        /* Replace audio clip with client version that plays audio */
        BBSMod.getFactoryCameraClips()
            .register(Link.bbs("audio"), AudioClientClip.class, new ClipFactoryData(Icons.SOUND, 0xffc825))
            .register(Link.bbs("video"), VideoClientClip.class, new ClipFactoryData(Icons.VIDEO_CAMERA, 0xd21f3c))
            .register(Link.bbs("tracker"), TrackerClientClip.class, new ClipFactoryData(Icons.USER, 0x4cedfc))
            .register(Link.bbs("curve"), CurveClientClip.class, new ClipFactoryData(Icons.ARC, 0xff1493));

        /* The client-side registries, each followed by the event that lets addons add to it.
         * They used to fill themselves in static initialisers, so the moment depended on who
         * touched the class first — a moment nobody chose and an addon could not aim at. */
        FormUtilsClient.setup();
        BBSMod.events.post(new RegisterFormRenderersEvent());

        UIFormEditor.setup();
        BBSMod.events.post(new RegisterFormEditorsEvent());
        BBSMod.events.post(new RegisterFormPanelsEvent());
        BBSMod.events.post(new RegisterReplayActionsEvent());

        UIClip.setup();
        BBSMod.events.post(new RegisterClipPanelsEvent());

        UIKeyframeFactory.setup();
        BBSMod.events.post(new RegisterKeyframeEditorsEvent());

        UIValueMap.setup();
        BBSMod.events.post(new RegisterValueWidgetsEvent());

        UIClipRenderers.setup();
        BBSMod.events.post(new RegisterClipRenderersEvent());

        TrackStyle.setup();
        BBSMod.events.post(new RegisterTrackStylesEvent());

        Importers.setup();
        BBSMod.events.post(new RegisterImportersEvent());

        BBSMod.events.post(new RegisterFrameOverlaysEvent());

        BBSMod.events.post(new RegisterPreviewOverlaysEvent());
        BBSMod.events.post(new RegisterFilmToolsEvent());

        /* Keybinds */
        this.bbs$createKeybinds();

        StructureWand.register();

        /* NOT PORTABLE: 26.3 dropped LevelRenderEvents.BEFORE_ENTITIES (no phase runs between opaque and
         * entities), so beginEntityPass() has no hook of its own - see the AFTER_SOLID_FEATURES block below. */

        /* 26.3 has no AFTER_ENTITIES phase. AFTER_SOLID_FEATURES is the terminal "solid geometry is in,
         * the model-view stack is still valid" hook it kept, and it is where the parallel cml26 branch
         * renders this exact form pass; picking it keeps parity instead of inventing new timing. */
        /* 26.3's only legal way for BBS to put vanilla-rendered content into the world image: sign the
         * form sampler up to the ENGINE's collector during the collect phase, so the engine prepares and
         * uploads the frame itself. A private prepareFrame inside the borrowed pass is illegal (command
         * encoder upload -> "Close the existing render pass before performing additional commands"),
         * which is what the QueueDispatch workaround hit. Ported from the reference
         * (bbs2 .../BBSModClient.java:553-580); this hook was missing in the port. */
        LevelRenderEvents.COLLECT_SUBMITS.register((context) ->
        {
            mchorse.bbs_mod.forms.FormSammler.anmelden(context.submitNodeCollector());
            mchorse.bbs_mod.film.FilmControllerContext.sammelDurchgang = true;

            try
            {
                if (UIScreen.getCurrentMenu() != null)
                {
                    UIScreen.getCurrentMenu().renderInWorld(context);
                }

                getFilms().render(context);
            }
            finally
            {
                mchorse.bbs_mod.film.FilmControllerContext.sammelDurchgang = false;
                mchorse.bbs_mod.forms.FormSammler.abmelden();
            }
        });

        LevelRenderEvents.AFTER_SOLID_FEATURES.register((context) ->
        {
            StructureWand.renderWorld(context);

            /* Forms draw here whether or not a shaderpack is loaded. 1.21.1 skipped this call under
             * Iris and drew them from its own chunk-layer hook instead, to land inside the pass Iris
             * was filling; that hook needs a LevelRenderContext rebuilt from render-state objects the
             * 1.21.11 Fabric API no longer hands out, so it is an empty stub here
             * (BBSRendering#onRenderChunkLayer). Keeping the 1.21.1 gate once the Iris sensor was
             * reconnected meant forms drew NOWHERE with shaders on — replays gone entirely.
             *
             * The span marks these draws as the world's own: under a shaderpack BBSShaders hands them
             * the world pipeline variants, the ones assigned to the pack's programs — the only draws
             * a pack composites into the frame instead of over. See BBSRendering#beginWorldForms. */
            boolean prevWorldForms = BBSRendering.beginWorldForms();

            try
            {
                /* 26.3: forms submitted here need the engine's collector, exactly like the reference
                 * (BBS2 BBSModClient registers FormSammler around AFTER_SOLID_FEATURES as well).
                 * Without it MobFormRenderer/BlockFormRenderer fall back to QueueDispatch and call
                 * FeatureRenderDispatcher.prepareFrame() inside the still-open solid pass, which
                 * rejects texture/vertex uploads ("Close the existing render pass..."). */
                /* This collector is registered after the engine's prepareFrame already drained the
                 * frame. Direct form draws still submit into it (as before), but FormTranslucentQueue
                 * must treat it as late (next frame with this frame's pose) and route its meshes to
                 * the same-frame QueueDispatch storage instead. The flag is cleared by abmelden()
                 * in the finally below. */
                mchorse.bbs_mod.forms.FormSammler.anmeldenSpaet(context.submitNodeCollector());

                try
                {
                    BBSRendering.renderCoolStuff(context);
                }
                finally
                {
                    mchorse.bbs_mod.forms.FormSammler.abmelden();
                }
            }
            finally
            {
                BBSRendering.endWorldForms(prevWorldForms);
            }

            if (BBSSettings.chromaSkyEnabled.get())
            {
                float d = BBSSettings.chromaSkyBillboard.get();

                if (d > 0)
                {
                    /* Chroma-sky billboard: a screen-filling chroma quad d blocks in front of the camera.
                     * This is the shader-proof half of the chroma sky: cancelling the vanilla sky pass keeps
                     * the frame at the chroma CLEAR colour, but anything that repaints "empty" pixels later —
                     * an Iris shaderpack's deferred/composite sky is the known case — paints over a clear
                     * colour, while it never paints over real geometry. The billboard IS real geometry
                     * (depth-tested, so everything nearer than d still shows), exactly as it worked on 1.21.1.
                     *
                     * Matrix note (1.21.11): the context stack is identity and the view rotation lives in the
                     * global RenderSystem modelview, so the camera rotation is composed ONTO the stack to
                     * cancel it (the BaseFilmController "relative" idiom) — the quad stays screen-fixed. */
                    /* 26.3: LevelRenderContext exposes poseStack() (matrices() is gone).
                     * NOTE(26.3): this chroma-sky billboard is a no-op today - the camera-rotation
                     * cancel and the FOV-derived size below are still TODO, so dd stays 0 and the quad
                     * is degenerate. Kept compiling so the placement (AFTER_SOLID_FEATURES) stays
                     * wired; finish it when PoseStack's rotation entry point is ported. */
                    PoseStack stack = context.poseStack();
                    Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
                    Integer fromCurve = BBSRendering.getChromaSkyColorArgb();
                    Color color = Colors.COLOR.set(fromCurve != null ? fromCurve : BBSSettings.chromaSkyColor.get());

                    stack.pushPose();
                    stack.last().pose().rotate(camera.rotation());
                    stack.last().normal().rotate(camera.rotation());
                    stack.translate(0F, 0F, -d);

                    BufferBuilder builder = Tesselator.getInstance().begin(PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

                    float fov = Minecraft.getInstance().options.fov().get().floatValue();
                    float dd = d * (float) Math.pow(fov / 40F, 2F);

                    Draw.fillQuad(builder, stack,
                        -dd, -dd, 0,
                        dd, -dd, 0,
                        dd, dd, 0,
                        -dd, dd, 0,
                        color.r, color.g, color.b, 1F
                    );

                    Draw.flushTriangles(builder);

                    stack.popPose();
                }
            }

            /* Every form has drawn by now (renderCoolStuff above is where replays, morphs and film
             * forms render), so this is where the deferred translucent pass replays — sorted far to
             * near, before the translucent terrain layer, the same place the 1.21.1 renderLayer hook
             * flushed it. WorldRendererMixin keeps a flush on render RETURN as a safety net for
             * anything that draws a form after this point; the second call is a no-op. */
            FormTranslucentQueue.flush();

            /* Every submit-node draw of this frame is in the private queue by now (world forms,
             * structure wand lines, particles, trails). The replay cannot happen here: this callback
             * runs inside the level's own render pass, and a CommandEncoder refuses to open a second
             * one. WorldRendererMixin flushes on LevelRenderer.render() RETURN instead. */
        });

        /* The procedural animator poses actor arms from the film's use state
         * (a drawn bow, a raised shield), and that state is computed here on
         * the client - hand it the lookup. */
        ItemUsePose.setSource(ThirdPersonItemUse::get);

        LevelRenderEvents.END_MAIN.register((context) ->
        {
            if (videoRecorder.isRecording() && BBSRendering.canRender)
            {
                minecraftSoundCapture.captureFrame();
                videoRecorder.recordFrame();
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
        {
            dashboard = null;
            DashboardWarmup.reset();
            worldExportSession.stop();
            videos.delete();

            /* Corners are raw coordinates: kept across a world change they would point the wand
             * at whatever now stands in their place */
            StructureSelection.clear();

            /* A panel export dies with its dashboard without finishing - the sound
             * capture must not keep accumulating into the next session */
            minecraftSoundCapture.end();

            films = new Films();

            ClientNetwork.resetHandshake();
            films.reset();
            cameraController.reset();
        });

        ClientTickEvents.START_CLIENT_TICK.register((client) ->
        {
            /* The frame is over: outside of drawing, the player is themselves
             * again and nothing of the film's use answers for them */
            LivePlayerItemUse.endFrame();

            videos.update();
            sounds.update();
            fonts.update();

            BBSRendering.startTick();

            /* The overlay palette is a DynamicTexture: CPU pixels only become the GPU texture on
             * upload(), and the model shader samples it as Sampler1. Without this the palette is
             * all-zero and every BBS model form renders as an opaque black silhouette (U4, and the
             * same root as black world forms). Same call, same place, as the reference. */
            mchorse.bbs_mod.forms.renderers.utils.FormUeberlagerung.hochladen();

            getFormCategories().getUserForms().flush();
        });

        ClientTickEvents.END_LEVEL_TICK.register((client) ->
        {
            Minecraft mc = Minecraft.getInstance();

            if (!mc.isPaused())
            {
                films.updateEndWorld();
            }

            BBSResources.tick();
        });

        ClientTickEvents.END_CLIENT_TICK.register((client) ->
        {
            /* Before anything draws text: 26.3 uploads a glyph's atlas page when the glyph is first
             * used, and the command encoder refuses that while a render pass is open - i.e. inside the
             * GUI pass, which is exactly where the first Chinese label of a fresh screen used to take
             * the client down. A tick runs with no pass open. */
            mchorse.bbs_mod.client.FontPrewarm.prewarmIfNeeded();

            /* Five seconds in, read a known-content texture back: tells "upload never landed" (sum 0) apart
             * from "sampling points elsewhere" (pixels present). One shot, then silent. */
            mchorse.bbs_mod.client.TextureDiagnostics.tick();

            /* Between frames nothing but the default framebuffer may be bound; report the first leak. */
            mchorse.bbs_mod.client.FramebufferAudit.check();


            Minecraft mc = Minecraft.getInstance();

            /* First tick after the client is up: the device and the shader sources exist now, so this is the
             * earliest moment a BBS pipeline can be compiled for real (see RenderPipelinesAccess). */
            /* Re-asserted every tick: a shader reload rebuilds the engine's pipeline cache from scratch,
             * which drops the wrapper that lets BBS pipelines compile from the mod jar. Two field reads. */
            BBSPipelineCache.install();

            RenderPipelinesAccess.validateOnce();

            if (mc.gui.screen() instanceof UIScreen screen)
            {
                screen.update();
            }

            cameraController.update();

            if (!mc.isPaused())
            {
                films.update();
                modelBlockItemRenderer.update();
                gunItemRenderer.update();
            }

            /* Animated textures keep going in BBS's own screens even while the game is paused
             * under them — the texture manager pauses it, the film editor doesn't, and a preview
             * should play in both. With no BBS screen the clock stops with the world, as vanilla's does. */
            if (!mc.isPaused() || mc.gui.screen() instanceof UIScreen)
            {
                textures.update();
            }

            /* Texture requests made inside a render pass are deferred to here: the pass cannot
             * ask a backend for a resource mid-encoding, and the first frame (entering a world,
             * a freshly placed model block) must not keep the error checker until some screen
             * happens to ask outside a pass. */
            textures.ladeAufgeschobene();

            worldExportSession.update();

            /* Build the dashboard while nothing is asking for it, so that the key below
             * opens one that is already there */
            DashboardWarmup.tick(mc);

            while (keyDashboard.consumeClick()) UIScreen.open(getDashboard());
            while (keyItemEditor.consumeClick()) this.keyOpenModelBlockEditor(mc);
            while (keyPlayFilm.consumeClick()) this.keyPlayFilm();
            while (keyPauseFilm.consumeClick()) this.keyPauseFilm();
            while (keyRecordReplay.consumeClick()) this.keyRecordReplay();
            while (keyRecordVideo.consumeClick()) this.keyRecordVideo(mc);
            while (keyPlayFilmAndRecord.consumeClick()) this.keyPlayFilmAndRecord();
            while (keyOpenReplays.consumeClick()) this.keyOpenReplays();
            while (keyOpenMorphing.consumeClick())
            {
                UIDashboard dashboard = getDashboard();

                UIScreen.open(dashboard);
                dashboard.setPanel(dashboard.getPanel(UIMorphingPanel.class));
            }
            while (keyDemorph.consumeClick()) ClientNetwork.sendPlayerForm(null);
            while (keyTeleport.consumeClick()) this.keyTeleport();

            if (mc.player != null)
            {
                boolean zoom = false;
                ItemStack stack = mc.player.getMainHandItem();

                if (gunZoom == null && zoom && stack.getItem() == BBSMod.GUN_ITEM)
                {
                    GunProperties properties = GunProperties.get(stack);

                    ClientNetwork.sendZoom(true);
                    gunZoom = new GunZoom(properties.fovTarget, properties.fovInterp, properties.fovDuration);
                }
            }
        });

        /* Baked structures hold sprite UVs — stale after resource reload (pack switch, F3+A) */
        InvalidateRenderStateCallback.EVENT.register(BakedStructure::invalidateAll);

        /* 26.3: HudRenderCallback 已移除，HUD 待接 */

        URLTextureErrorCallback.EVENT.register((url, error) ->
        {
            UIBaseMenu menu = UIScreen.getCurrentMenu();

            if (menu != null)
            {
                url = url.substring(0, MathUtils.clamp(url.length(), 0, 40));

                if (error == URLError.FFMPEG)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_FFMPEG.format(url));
                }
                else if (error == URLError.HTTP_ERROR)
                {
                    menu.context.notifyError(UIKeys.TEXTURE_URL_ERROR_HTTP.format(url));
                }
            }
        });

        this.bbs$registerRuntime();
    }

    /** Keybinds, created in one place so the startup method stays readable and small enough
     * for the JIT to compile as one unit (see the class comment on onInitializeClient). */
    private void bbs$createKeybinds()
    {
        keyDashboard = this.createKey("dashboard", "key.keyboard.0");
        keyItemEditor = this.createKey("item_editor", "key.keyboard.home");
        keyPlayFilm = this.createKey("play_film", "key.keyboard.right.control");
        keyPauseFilm = this.createKey("pause_film", "key.keyboard.backslash");
        keyRecordReplay = this.createKey("record_replay", "key.keyboard.right.alt");
        keyRecordVideo = this.createKey("record_video", "key.keyboard.f4");
        keyPlayFilmAndRecord = this.createKey("play_film_and_record", "key.keyboard.f6");
        keyOpenReplays = this.createKey("open_replays", "key.keyboard.right.shift");
        keyOpenMorphing = this.createKey("open_morphing", "key.keyboard.b");
        keyDemorph = this.createKey("demorph", "key.keyboard.period");
        keyTeleport = this.createKey("teleport", "key.keyboard.y");
        keyZoom = this.createKeyMouse("zoom", 2);
    }

    /** Runtime registries: network, entity/block-entity renderers, the item special renderers,
     * the asset folders and the "client ready" event. Split out for the same reason as above. */
    private void bbs$registerRuntime()
    {
        BBSRendering.setup();

        /* Network */
        ClientNetwork.setup();

        /* Entity renderers */
        EntityRendererRegistry.register(BBSMod.ACTOR_ENTITY, ActorEntityRenderer::new);
        EntityRendererRegistry.register(BBSMod.GUN_PROJECTILE_ENTITY, GunProjectileEntityRenderer::new);

        /* 1.21.11: net.fabricmc.fabric.impl...BlockEntityRendererRegistryImpl is gone; use the public
         * BlockEntityRendererRegistry API. This compiles once ModelBlockEntityRenderer adopts the 2-type-arg
         * BlockEntityRenderer<T, S extends BlockEntityRenderState> form (migrated separately). */
        BlockEntityRendererRegistry.register(BBSMod.MODEL_BLOCK_ENTITY, ModelBlockEntityRenderer::new);

        /* 1.21.11 item models: gun and model-block items render their BBS Form through a
         * SpecialModelRenderer. The queue defers every draw, so the renderer captures the
         * form's immediate pipeline (FormRenderCapture, hooked into RenderLayer#draw) and
         * replays it into queue commands — one mechanism for hand, ground and GUI. */
        ItemModelsAccess.registerSpecial(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "gun"), GunSpecialRenderer.Unbaked.MAP_CODEC);
        ItemModelsAccess.registerSpecial(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "model_block"), ModelBlockSpecialRenderer.Unbaked.MAP_CODEC);

        /* TEMP(debug) [BBS-ITEM]: proves the special-renderer table was actually filled this run. */
        mchorse.bbs_mod.forms.ItemProbe.zeile("register src=gun,model_block");

        /* Create folders */
        BBSMod.getAudioFolder().mkdirs();
        BBSMod.getAssetsPath("textures").mkdirs();

        for (String path : List.of("alex", "alex_simple", "steve", "steve_simple"))
        {
            BBSMod.getAssetsPath("models/emoticons/" + path + "/").mkdirs();
        }

        for (String path : List.of("alex", "alex_bends", "eyes", "eyes_1px", "steve", "steve_bends"))
        {
            BBSMod.getAssetsPath("models/player/" + path + "/").mkdirs();
        }

        BBSMod.events.post(new BBSClientReadyEvent());

        /* NanoVG reachability probe for the film-panel decision (one line, see NanoSmoke). */
        mchorse.bbs_mod.client.NanoSmoke.pruefe();
    }

    private void keyRecordVideo(Minecraft mc)
    {
        if (worldExportSession.isExporting())
        {
            worldExportSession.cancel();

            return;
        }

        worldExportSession.start(null, null);
    }

    /**
     * BBS 2.7 stored raw GLFW key codes (GLFW_KEY_0 == 48 and so on). 26.3's
     * {@link InputConstants.Type#KEYBOARD} no longer indexes keys by those codes: 48 now maps to
     * "right bracket" and 345 to an unnamed key, which is exactly why the controls screen showed
     * "key.keyboard.345" rows and every BBS bind pointed at the wrong physical key. Keys are
     * resolved by their translation name instead, which is layout-independent and stable.
     */
    private KeyMapping createKey(String id, String keyName)
    {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key." + BBSMod.MOD_ID + "." + id,
            InputConstants.getKey(keyName).getType(),
            InputConstants.getKey(keyName).getValue(),
            KEY_CATEGORY
        ));
    }

    private KeyMapping createKeyMouse(String id, int button)
    {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key." + BBSMod.MOD_ID + "." + id,
            InputConstants.Type.MOUSE,
            button,
            KEY_CATEGORY
        ));
    }

    private void keyOpenModelBlockEditor(Minecraft mc)
    {
        ItemStack stack = mc.player.getItemBySlot(EquipmentSlot.MAINHAND);
        ModelBlockItemRenderer.Item item = modelBlockItemRenderer.get(stack);
        GunItemRenderer.Item gunItem = gunItemRenderer.get(stack);

        if (item != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(item.entity.getProperties()));
        }
        else if (gunItem != null)
        {
            UIScreen.open(new UIModelBlockEditorMenu(gunItem.properties));
        }
    }

    private void keyPlayFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.playFilm(panel.getData().getId(), false);
        }
    }

    /**
     * Start video recording and film playback together (F6). Recording stops
     * automatically when the film finishes.
     */
    private void keyPlayFilmAndRecord()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);

        if (panel.getData() == null)
        {
            return;
        }

        String filmId = panel.getData().getId();

        if (worldExportSession.isExporting())
        {
            /* Toggle off only this film's combo; ignore the key while an unrelated recording runs. */
            if (filmId.equals(worldExportSession.getFilmId()))
            {
                worldExportSession.cancel();
            }

            return;
        }

        worldExportSession.start(filmId, panel.getData());
    }

    private void keyPauseFilm()
    {
        if (getDashboardIfCreated() == null)
        {
            return;
        }

        UIFilmPanel panel = getDashboard().getPanel(UIFilmPanel.class);
        if (panel.getData() != null)
        {
            Films.pauseFilm(panel.getData().getId());
        }
    }

    private void keyRecordReplay()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null && panel.getData() != null)
        {
            Recorder recorder = getFilms().getRecorder();

            if (recorder != null)
            {
                recorder = BBSModClient.getFilms().stopRecording();

                if (recorder == null || recorder.hasNotStarted() || panel.getData() == null)
                {
                    return;
                }

                panel.applyRecordedKeyframes(recorder, panel.getData());
            }
            else
            {
                Replay replay = panel.replayEditor.getReplay();
                int index = panel.getData().replays.getList().indexOf(replay);

                if (index >= 0)
                {
                    getFilms().startRecording(panel.getData(), index, 0);
                }
            }
        }
    }

    private void keyOpenReplays()
    {
        UIDashboard dashboard = getDashboard();

        UIScreen.open(dashboard);

        if (dashboard.getPanels().panel instanceof UIFilmPanel panel && panel.getData() != null)
        {
            panel.showPanel(panel.replayEditor);
        }
        else
        {
            dashboard.setPanel(dashboard.getPanel(UIFilmPanel.class));
        }
    }

    private void keyTeleport()
    {
        UIDashboard dashboard = getDashboard();
        UIFilmPanel panel = dashboard.getPanel(UIFilmPanel.class);

        if (panel != null)
        {
            panel.replayEditor.teleport();
        }
    }

    public static String getLanguageKey()
    {
        return getLanguageKey(BBSSettings.language.get());
    }

    public static String getLanguageKey(String key)
    {
        if (key.isEmpty())
        {
            key = Minecraft.getInstance().options.languageCode;
        }

        return key;
    }

    public static void reloadLanguage(String language)
    {
        l10n.reload(language, BBSMod.getProvider());
    }
}
