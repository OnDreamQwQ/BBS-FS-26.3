package mchorse.bbs_mod.ui.framework;

import net.minecraft.client.DeltaTracker;

import mchorse.bbs_mod.utils.BBSKeys;
import net.minecraft.client.renderer.rendertype.RenderType;


import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.PixelArt;
import mchorse.bbs_mod.importers.IImportPathProvider;
import mchorse.bbs_mod.importers.ImporterContext;
import mchorse.bbs_mod.importers.Importers;
import mchorse.bbs_mod.importers.types.IImporter;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.ui.utils.keys.SdlInput;
import mchorse.bbs_mod.ui.utils.IFileDropListener;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.FFMpegUtils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class UIScreen extends Screen implements IFileDropListener
{
    private UIBaseMenu menu;

    /* TEMP(debug): 首帧后只打印一次元素树。 */
    private static boolean TREE_DUMPED;
    private UIRenderingContext context;

    public static void open(UIBaseMenu menu)
    {
        /* 26.3 routes screen changes through the deferred GUI: Minecraft#setScreen is gone and the
         * equivalent pair is Gui#setScreen plus Minecraft#setScreenAndShow. Use the latter, which
         * also publishes the new screen to the GUI queue. */
        Minecraft.getInstance().setScreenAndShow(new UIScreen(Component.empty(), menu));
    }

    public static UIBaseMenu getCurrentMenu()
    {
        Screen currentScreen = Minecraft.getInstance().gui.screen();

        if (currentScreen instanceof UIScreen uiScreen)
        {
            return uiScreen.menu;
        }

        return null;
    }

    public UIScreen(Component title, UIBaseMenu menu)
    {
        super(title);

        Minecraft mc = Minecraft.getInstance();

        this.menu = menu;
        /* Placeholder GuiGraphicsExtractor just so the UIRenderingContext/Batcher2D exist for layout/event wiring.
         * It is NEVER drawn into: render() swaps in vanilla's live per-frame DrawContext via
         * this.context.setContext(...) before any drawing happens (two-phase GUI, 1.21.6+). */
        /* Placeholder context so layout/event wiring can run before the first frame. render() swaps the
         * live per-frame GuiGraphicsExtractor in before anything is drawn, so this one only has to exist
         * and carry the right unscaled size. */
        this.context = new UIRenderingContext(new GuiGraphicsExtractor(
            mc,
            new GuiRenderState(),
            mc.getWindow().getGuiScaledWidth(),
            mc.getWindow().getGuiScaledHeight()
        ));

        this.menu.context.setup(this.context);
    }

    public void update()
    {
        this.menu.update();
    }

    private static long bbs$previewReportAt;
    private static final java.util.Set<String> bbs$previewFailures = new java.util.HashSet<>();

    /** Capped, de-duplicated reporting for preview-pass failures (see renderInWorld). */
    private static void bbs$reportPreviewFailure(Exception e)
    {
        String key = String.valueOf(e);

        if (bbs$previewFailures.size() < 8 && bbs$previewFailures.add(key))
        {
            org.slf4j.LoggerFactory.getLogger("BBS/preview").error("[BBS-PREVIEW] pass failed: " + key, e);
        }
    }

    public void renderInWorld(LevelRenderContext context)
    {
        this.menu.renderInWorld(context);

        /* Render in-panel 3D model previews into their off-screen textures HERE — during the world phase,
         * OUTSIDE the two-phase-GUI recording window. The model's immediate entity RenderType.draw opens
         * its own GPU render pass, and during Screen.render the GUI colour-write mask has alpha disabled
         * (which would zero the FBO alpha); rendering here avoids both. Screen.render then only RECORDS the
         * cached blit (isolated on its own root layer so it composites correctly). */
        java.util.List<UIModelRenderer> previews = this.menu.getRoot().getChildren(UIModelRenderer.class);

        if (!previews.isEmpty() && bbs$previewReportAt != (System.currentTimeMillis() / 4000L))
        {
            bbs$previewReportAt = System.currentTimeMillis() / 4000L;
            org.slf4j.LoggerFactory.getLogger("BBS/preview").info("[BBS-PREVIEW] renderers=" + previews.size());
        }

        /* The previews are NOT drawn here any more: renderInWorld runs inside the level's render pass, and
         * the preview needs a pass of its own (it clears its off-screen target and flushes its own queue).
         * 26.3 rejects that with "Close the existing render pass before performing additional commands",
         * which surfaced as an empty model panel with only this line in the log. The reference port renders
         * previews through a picture-in-picture renderer, i.e. in a phase with no pass open; the equivalent
         * here is the client tick, see renderPreviewsOnTick(). */
    }

    /**
     * Draw every open model preview into its off-screen texture.
     *
     * <p>Called from {@code ClientTickEvents.END_CLIENT_TICK}: that runs between frames, i.e. with no render
     * pass open, which is the one thing the preview pass needs. From the world phase it threw every frame and
     * was swallowed, so the panel showed its 2D chrome and nothing else.</p>
     */
    public static void renderPreviewsOnTick()
    {
        if (!(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof UIScreen screen))
        {
            return;
        }

        java.util.List<UIModelRenderer> previews = screen.menu.getRoot().getChildren(UIModelRenderer.class);

        for (UIModelRenderer renderer : previews)
        {
            try
            {
                renderer.renderModelToTexture(screen.menu.context);
            }
            catch (Exception e)
            {
                bbs$reportPreviewFailure(e);
            }
        }
    }

    
    public void onFilesDropped(List<Path> paths)
    {
        /* 26.3 removed Screen#onFilesDropped: file drag-and-drop no longer reaches screens, so BBS's
         * drop targets (skin/audio/texture panels) have no event source. Nothing to forward. */

        String[] filePaths = new String[paths.size()];
        int i = 0;

        for (Path path : paths)
        {
            filePaths[i] = path.toAbsolutePath().toString();

            i += 1;
        }

        this.acceptFilePaths(filePaths);
    }


    /**
     * Hide or restore vanilla's HUD, and with it the first-person hands (F1 does both).
     *
     * <p>26.2 dropped {@code Options.hideGui}: the flag now lives on {@code Gui.hud} and is write-only
     * through {@code toggle()} - there is no {@code setHidden}. So read first, toggle only when the target
     * differs. This is exactly what the reference port does in {@code UIScreen.added()/removed()}
     * ({@code setHudHidden(boolean)} there), and it is why our previous approach - a flag plus a
     * {@code Gui#extractRenderState} cancel - never hid anything: that cancel has to bail out whenever a
     * Screen is current (otherwise the screen itself is not extracted either), and the editor IS a Screen,
     * so the hotbar and the hands stayed visible the whole time the editor was open.</p>
     */
    private static void setHudHidden(boolean hidden)
    {
        net.minecraft.client.gui.Hud hud = net.minecraft.client.Minecraft.getInstance().gui.hud;

        if (hud.isHidden() != hidden)
        {
            hud.toggle();
        }
    }

    @Override
    public void added()
    {
        /* 26.3: the hook that fires when this screen becomes current is Screen.added(). The port kept
         * the old name onDisplayed() and never overrode added(), so onDisplayed() had no caller at all -
         * which meant menu.onOpen(null) never ran, i.e. no panels.open(), no setPanel(), no panel bodies.
         * Reference for this wiring: bbs 3.0-beta-10-26.3 (its added() = scale.open + super.added() +
         * menu.onOpen(null) + hudHidden). */
        super.added();

        this.onDisplayed();
    }
    @Override
    public void removed()
    {
        BBSModClient.setCustomGUIScale(false);
        /* Put the window back on vanilla's scale on the way out (see onDisplayed). */
        this.minecraft.resizeGui();

        super.removed();

        this.menu.onClose(null);

        if (this.menu.canHideHUD())
        {
            BBSRendering.hudHiddenByMenu = false;
            setHudHidden(false);
        }
    }

    
    public void onDisplayed()
    {
        BBSModClient.setCustomGUIScale(true);
        /* 26.3 has no onResolutionChanged(). ui_scale only reaches the window through
         * resizeGui() -> Window.setGuiScale(), and every consumer reads it from there: the GUI projection
         * takes WindowRenderState.guiScale (GameRenderer fills it from Window.getGuiScale() each frame) and
         * WindowMixin's TAIL hook rewrites guiScaledWidth/Height. Without this call the window stayed at
         * vanilla's integer scale while getGUIScale() below already returned ui_scale, so the interface was
         * laid out and projected at 4 and clipped by GuiRendererMixin at 2 -- every clipped element (which is
         * all of them, panels and the landing backdrop clip themselves) landed in the top-left quarter. */
        this.minecraft.resizeGui();

        /* 26.3 removed Screen#onDisplayed (Screen declares only added/removed/onClose); our added()
         * already drives this method, so there is nothing to chain to. */

        this.menu.onOpen(null);

        if (this.menu.canHideHUD())
        {
            BBSRendering.hudHiddenByMenu = true;
            setHudHidden(true);
        }
    }

    
    /* 26.3 renamed the pause hook: Screen declares `isPauseScreen()`, not `shouldPause()`, so the old
     * name was a dead override and BBS's menus never paused/hid the world the way they used to. */
    @Override
    public boolean isPauseScreen()
    {
        return this.menu.canPause();
    }

    @Override
    protected void init()
    {
        super.init();

        /* TEMP(debug): 分辨"界面尺寸不对"是坐标单位问题还是缩放被套了两层。 */
        System.out.println("[BBS-UI] screen=" + this.width + "x" + this.height
            + " scaled=" + this.minecraft.getWindow().getGuiScaledWidth() + "x" + this.minecraft.getWindow().getGuiScaledHeight()
            + " guiScale=" + this.minecraft.getWindow().getGuiScale()
            /* TEMP(debug): if the window is answering with the film's export size, the interface is laid out at
             * video resolution on a big screen -- the classic "everything looks tiny / half the panel is off
             * screen". These three say whether that substitution was active while this screen was created. */
            + " video=" + BBSRendering.getVideoWidth() + "x" + BBSRendering.getVideoHeight()
            + " canReplace=" + BBSRendering.canReplaceFramebuffer()
            + " renderingWorld=" + BBSRendering.isRenderingWorld()
            + " customSize=" + BBSRendering.isCustomSize());

        /* TEMP(debug): 界面只剩底栏时，先看元素树到底建了几层、每层坐标是不是都跑到屏幕外。 */
        StringBuilder dump = new StringBuilder();
        dump.append("[BBS-TREE] menu=").append(this.menu.getClass().getSimpleName())
            .append(" main=").append(countElements(this.menu.main))
            .append(" overlay=").append(countElements(this.menu.overlay))
            .append(" root=").append(countElements(this.menu.getRoot()));
        System.out.println(dump);
        dumpTree(this.menu.main, "  main", 0, 12);

        this.menu.resize(this.width, this.height);
    }

    @Override
    public void resize(int width, int height)
    {
        super.resize(width, height);

        this.menu.resize(width, height);
    }

    /* TEMP(debug): 元素树统计 / 打印，确认面板是否真的建出来、坐标是否出界。 */
    private static int countElements(UIElement element)
    {
        if (element == null)
        {
            return 0;
        }

        int total = 1;

        for (IUIElement child : element.getChildren())
        {
            if (child instanceof UIElement ui)
            {
                total += countElements(ui);
            }
            else
            {
                total += 1;
            }
        }

        return total;
    }

    private static void dumpTree(UIElement element, String indent, int depth, int maxChildren)
    {
        if (element == null || depth > 3)
        {
            return;
        }

        int printed = 0;

        for (IUIElement child : element.getChildren())
        {
            if (printed++ >= maxChildren)
            {
                System.out.println(indent + "…(+more)");
                break;
            }

            if (child instanceof UIElement ui)
            {
                System.out.println(indent + " " + ui.getClass().getSimpleName()
                    + " [" + ui.area.x + "," + ui.area.y + " " + ui.area.w + "x" + ui.area.h + "]"
                    + (ui.isVisible() ? "" : " HIDDEN"));

                dumpTree(ui, indent + "   ", depth + 1, 6);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled)
    {
        try
        {
            /* 26.3 hands out SDL button indices (left = 1, right = 3); BBS compares against GLFW
             * numbers (left = 0, right = 1). Passing the raw value made every left click look like
             * a right click, which is why buttons and the colour picker ignored the mouse while the
             * screen still behaved normally otherwise. */
            return this.menu.mouseClicked((int) click.x(), (int) click.y(), SdlInput.toButton(click.button()));
        }
        catch (RuntimeException | Error e)
        {
            return this.report("mouse click", e);
        }
    }

    /**
     * Log a failure of an input handler before Minecraft wraps it into a crash report: building
     * that report can itself fail (a mixin of another mod loading a class mid-transformation),
     * and then the original stack is gone with it.
     */
    private boolean report(String action, Throwable e)
    {
        System.err.println("[BBS UI] Unhandled exception on " + action + " in " + this.menu.getClass().getSimpleName());
        e.printStackTrace();

        if (e instanceof RuntimeException runtime)
        {
            throw runtime;
        }

        throw (Error) e;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount)
    {
        return this.menu.mouseScrolled((int) mouseX, (int) mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click)
    {
        try
        {
            return this.menu.mouseReleased((int) click.x(), (int) click.y(), SdlInput.toButton(click.button()));
        }
        catch (RuntimeException | Error e)
        {
            return this.report("mouse release", e);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent input)
    {
        try
        {
            /* 26.3 reports SDL scancodes, while the whole BBS UI compares against GLFW codes
             * (BBSKeys.GLFW_*), so the two have to be translated at this boundary - exactly like
             * bbs 3.0-beta-10-26.3 does. Leaving the raw scancode in place made ESC arrive as 41
             * instead of 256, so neither the menu's isPressed(ESCAPE) nor the old shortcut here
             * ever matched and the dashboard could not be closed. ESC now travels the normal path:
             * UIBaseMenu.handleKey -> isPressed(ESCAPE) -> closeMenu(). */
            int key = SdlInput.toKey(input.key());

            /* Last-resort typing path. 26.3 delivers characters through KeyboardHandler.charTyped only on some
             * input paths (see bbs$charPathAlive), and the mixin that feeds typing from keyPress is a separate
             * injection that can fail to apply on its own. When the character path has never fired, derive the
             * character from the translated key and let the menu decide whether a text box takes it - a box only
             * reports consumption while it holds focus, so shortcuts keep working whenever nothing is focused. */
            if (!bbs$charPathAlive && this.bbs$typeFromKey(input, key))
            {
                return true;
            }

            return this.menu.handleKey(key, input.key(), BBSRendering.lastAction, SdlInput.toModifiers(input.modifiers()));
        }
        catch (RuntimeException | Error e)
        {
            return this.report("key press", e);
        }
    }

    @Override
    public boolean keyReleased(KeyEvent input)
    {
        return this.menu.handleKey(SdlInput.toKey(input.key()), input.key(), BBSKeys.GLFW_RELEASE, SdlInput.toModifiers(input.modifiers()));
    }

    /**
     * Feed one character derived from a key press into the open menu. Returns true when a text box consumed it,
     * which is the only case where the key press must not also act as a BBS shortcut.
     *
     * <p>Control/alt/super mean the user is invoking a shortcut rather than typing, so those pass through
     * untouched. Shift is folded into the character instead, because that is what a text box expects
     * ("A" rather than "a" with shift held).</p>
     */
    private boolean bbs$typeFromKey(KeyEvent input, int glfwKey)
    {
        if (this.menu == null)
        {
            return false;
        }

        int modifiers = input.modifiers();

        /* 1 = shift, 2 = control, 4 = alt, 8 = super (the GLFW bit values; BBSKeys keeps keys, not modifiers). */
        if ((modifiers & (2 | 4 | 8)) != 0)
        {
            return false;
        }

        int character = bbs$characterForKey(glfwKey, (modifiers & 1) != 0);

        return character != 0 && this.menu.bbs$handleTextInputConsumes(character);
    }

    /** The character a key produces, or 0 when it produces none (arrows, F-keys, modifiers, ...). */
    private static int bbs$characterForKey(int key, boolean shift)
    {
        if (key >= BBSKeys.GLFW_KEY_A && key <= BBSKeys.GLFW_KEY_Z)
        {
            return (shift ? 'A' : 'a') + (key - BBSKeys.GLFW_KEY_A);
        }

        if (key >= BBSKeys.GLFW_KEY_0 && key <= 57)
        {
            return shift ? ")!@#$%^&*(".charAt(key - BBSKeys.GLFW_KEY_0) : key;
        }

        switch (key)
        {
            case BBSKeys.GLFW_KEY_SPACE: return ' ';
            case BBSKeys.GLFW_KEY_COMMA: return shift ? '<' : ',';
            case BBSKeys.GLFW_KEY_PERIOD: return shift ? '>' : '.';
            case BBSKeys.GLFW_KEY_SLASH: return shift ? '?' : '/';
            case BBSKeys.GLFW_KEY_MINUS: return shift ? '_' : '-';
            case BBSKeys.GLFW_KEY_EQUAL: return shift ? '+' : '=';
            default: return 0;
        }
    }

    /**
     * Whether vanilla actually reaches {@link #charTyped(CharacterEvent)}. 26.3 routes typing through
     * {@code KeyboardHandler.textInput(long, String)} for composed/IME input and through {@code charTyped}
     * otherwise; diagnostics showed the latter never firing, so the mixin on {@code textInput} feeds the
     * text here - but only while this flag is still false, so a platform that does call charTyped never
     * receives the same character twice.
     */
    public static boolean bbs$charPathAlive;

    @Override
    public boolean charTyped(CharacterEvent input)
    {
        bbs$charPathAlive = true;

        if (this.menu != null)
        {
            this.menu.handleTextInput(input.codepoint());
        }

        return true;
    }

    /** Feed one code point produced from a raw key press; true when a text box consumed it. */
    public boolean bbs$feedTyped(int codepoint)
    {
        return this.menu != null && this.menu.bbs$handleTextInputConsumes(codepoint);
    }

    /**
     * Fallback entry point for {@code KeyboardHandler.textInput}: forwards every code point of a text input
     * event to the menu as if it had been typed.
     *
     * <p>Returns the number of code points a <b>text box actually consumed</b>, not the number offered. The
     * difference matters twice over: the caller cancels the vanilla dispatch on a non-zero result (offering
     * without consuming would swallow typing that belongs to somebody else), and the count is the only evidence
     * that distinguishes "the event never arrived" from "it arrived but no box has focus" — the second is what
     * a dead text field looks like, and it is silent.</p>
     */
    public int bbs$textInput(String text)
    {
        if (this.menu == null || text == null || text.isEmpty())
        {
            return 0;
        }

        int consumed = 0;

        for (int i = 0; i < text.length(); )
        {
            int codePoint = text.codePointAt(i);

            if (this.menu.bbs$handleTextInputConsumes(codePoint))
            {
                consumed += 1;
            }

            i += Character.charCount(codePoint);
        }

        return consumed;
    }

    
    /* 26.3 renamed Screen's per-frame hooks: `renderBackground` -> `extractBackground`, and there is no
     * `render(GuiGraphicsExtractor, ...)` on Screen at all any more (verified against Screen.class in the
     * 26.3 client jar: the identifiers `render` / `renderBackground` / `renderWithTooltip` / `drawString`
     * are absent, `extractRenderState` / `extractBackground` are present). Overriding the old names left the
     * screen enabled but permanently blank -- nothing threw, the methods were simply never called. */
    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)
    {}

    /* 26.3 belt-and-braces for ESC: even if our keyPressed override never sees the press, vanilla
     * asks this before closing a screen - answering true guarantees ESC always leaves the dashboard. */
    @Override
    public boolean shouldCloseOnEsc()
    {
        return true;
    }

    
    /* 26.3: Screen's draw entry point is extractRenderState(GuiGraphicsExtractor,int,int,float); the old
     * render(...) hook no longer exists on Screen, so overriding it was silently dead code. */
    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)
    {
        /* Component is drawn with vanilla's programs, which are shared with the
         * world's text, so the pixel art ones are only allowed for the span
         * where BBS's UI is what's being drawn */
        PixelArt.setDrawingUI(true);

        try
        {
            /* Two-phase GUI (1.21.6+): vanilla only composites the GuiRenderState that belongs to the
             * GuiGraphicsExtractor it hands to render(). Draw the whole BBS UI into THIS live context, not the
             * placeholder built in the constructor, or nothing reaches the screen. */
            this.context.setContext(context);

            DeltaTracker tick = this.minecraft.getDeltaTracker();

            this.menu.context.setTransition(tick.getGameTimeDeltaPartialTick(false));
            this.menu.renderMenu(this.context, mouseX, mouseY);
            this.menu.context.render.executeRunnables();

            /* TEMP(debug): 首帧渲染之后才有真实布局（init 时全 0x0 是时序问题，不是没布局）。 */
            if (!TREE_DUMPED)
            {
                TREE_DUMPED = true;

                System.out.println("[BBS-TREE2] post-layout main=" + countElements(this.menu.main)
                    + " overlay=" + countElements(this.menu.overlay));
                dumpTree(this.menu.main, "  post", 0, 12);
            }
        }
        finally
        {
            PixelArt.setDrawingUI(false);
        }
    }

    @Override
    public void acceptFilePaths(String[] paths)
    {
        if (this.menu != null)
        {
            if (!FFMpegUtils.checkFFMPEG())
            {
                this.menu.context.notifyError(UIKeys.IMPORTER_FFMPEG_NOTIFICATION);

                return;
            }

            File directory = null;
            boolean open = true;

            for (IImportPathProvider provider : this.menu.getRoot().getChildren(IImportPathProvider.class))
            {
                directory = provider.getImporterPath();

                if (directory != null)
                {
                    open = false;

                    break;
                }
            }

            List<File> files = new ArrayList<>();

            for (String path : paths)
            {
                File file = new File(path);

                if (file.exists())
                {
                    files.add(file);
                }
            }

            ImporterContext context = new ImporterContext(files, directory);

            for (IImporter importer : Importers.getImporters())
            {
                if (importer.canImport(context))
                {
                    importer.importFiles(context);

                    if (open)
                    {
                        UIUtils.openFolder(context.getDestination(importer));
                    }

                    this.menu.context.notifySuccess(UIKeys.IMPORTER_SUCCESS_NOTIFICATION.format(importer.getName()));

                    return;
                }
            }
        }
    }
}