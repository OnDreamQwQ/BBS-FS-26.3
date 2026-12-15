package mchorse.bbs_mod.ui.framework;
import mchorse.bbs_mod.utils.BBSKeys;
import com.mojang.blaze3d.systems.RenderSystem;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.ui.framework.elements.IFocusedUIElement;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.IViewport;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.IViewportStack;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.InterfaceBlur;
import mchorse.bbs_mod.ui.utils.renderers.InputRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import org.lwjgl.glfw.GLFW;
/**
 * Base class for GUI screens using this framework
 */
public abstract class UIBaseMenu
{
    /** F8 toggle for the transform gizmo / axes. Read through {@link #shouldRenderAxes()}, which also
     *  honours the hold-to-hide key, rather than directly. */
    public static boolean renderAxes = true;

    private static InputRenderer inputRenderer = new InputRenderer();

    /**
     * Whether the transform gizmo / axes should be drawn (and pickable) right now: the F8 toggle
     * {@link #renderAxes} is on AND the hold-to-hide key ({@link Keys#TRANSFORMATIONS_HIDE_GIZMO}) is
     * not being held. Gizmo render, its stencil pass and picking all gate on this, so holding the key
     * hides everything at once. The held state is polled (the keybind system only dispatches presses,
     * not holds).
     */
    public static boolean shouldRenderAxes()
    {
        return renderAxes && !isHideGizmoHeld();
    }

    /** Whether the hold-to-hide gizmo key ({@link Keys#TRANSFORMATIONS_HIDE_GIZMO}) is currently held.
     *  Use this to suppress gizmo stencil/picking at sites that aren't otherwise gated by the F8
     *  {@link #renderAxes} flag, so the hold removes them without altering F8's behaviour. */
    public static boolean isHideGizmoHeld()
    {
        return Keys.TRANSFORMATIONS_HIDE_GIZMO.isHeld();
    }

    private UIRootElement root;
    public UIElement main;
    public UIElement overlay;
    public UIContext context;
    public Area viewport = new Area();

    public int width;
    public int height;

    public UIBaseMenu()
    {
        this.context = new UIContext(this);

        this.root = new UIRootElement(this.context);
        this.root.markContainer().full(this.viewport);

        this.main = new UIElement();
        this.main.full(this.viewport);
        this.overlay = new UIElement();
        this.overlay.full(this.viewport);
        this.root.add(this.main, this.overlay);

        UIElement popka = new UIElement();

        popka.keys().register(Keys.KEYBINDS, () -> this.context.toggleKeybinds());
        popka.keys().register(Keys.TRANSFORMATIONS_TOGGLE_AXES, () -> renderAxes = !renderAxes);
        popka.keys().register(Keys.UI_SCALE_INC, () -> changeUIScale(0.25F));
        popka.keys().register(Keys.UI_SCALE_DEC, () -> changeUIScale(-0.25F));
        this.root.add(popka);

        this.context.keybinds.relative(this.viewport).wh(0.5F, 1F);
    }

    /**
     * Step the ui_scale setting from the keyboard shortcuts. When the setting is
     * in the "use Minecraft's scale" mode (0), stepping starts from the actual
     * on-screen scale instead of jumping to an unrelated stored value. The result
     * stays in [0.5, 4], so the shortcuts can't accidentally fall back into the
     * 0 = auto mode; the resize itself happens through the setting's callback.
     */
    private static void changeUIScale(float delta)
    {
        float current = BBSSettings.userIntefaceScale.get();

        if (current <= 0F)
        {
            current = BBSModClient.getGUIScale();
        }

        BBSSettings.userIntefaceScale.set(MathUtils.clamp(current + delta, 0.5F, 4F));
    }

    public UIRootElement getRoot()
    {
        return this.root;
    }

    public boolean canHideHUD()
    {
        return true;
    }

    public boolean canPause()
    {
        return true;
    }

    /**
     * Who has taken the mouse over - the flight camera, while it flies itself around with the
     * pointer hidden. Null when nobody has, which is the usual case.
     *
     * <p>While it is set, every mouse event goes to that element and to nothing else: the
     * cursor is somewhere the user can't see, so a click let through to the interface would
     * land on whatever the turning happened to sweep the cursor over - a context menu in the
     * timeline, opened by a look downwards.</p>
     */
    public IUIElement getPointerOwner()
    {
        return null;
    }

    /**
     * Whether the pointer is hidden, so there is no cursor on screen to draw anything beside -
     * the tutorial mouse is drawn at the pointer, and a mouse floating around a cursor that
     * isn't there is worse than no mouse at all.
     */
    public boolean isPointerHidden()
    {
        return this.getPointerOwner() != null;
    }

    public boolean canRefresh()
    {
        return true;
    }

    public void onOpen(UIBaseMenu oldMenu)
    {}

    public void onClose(UIBaseMenu nextMenu)
    {}

    public void update()
    {
        this.context.update();
    }

    public void resize(int width, int height)
    {
        this.width = width;
        this.height = height;

        this.viewport.set(0, 0, this.width, this.height);
        this.viewportSet();

        this.context.pushViewport(this.viewport);
        this.root.resize();
        this.context.popViewport();
    }

    protected void viewportSet()
    {}

    /** How many click dispatches the diagnostic below will report (see bbs$logClick). */
    private static int clickLogs;

    /**
     * Name the element that took a mouse click, and what happened to the focus.
     *
     * <p>A click that lands on nothing and a click that lands on the wrong element look identical from
     * the outside: the field the user aimed at stays unfocused either way. This is the one place every
     * click passes through, so it is also the only place that can say which of the two it was.</p>
     */
    private void bbs$logClick(int mouseX, int mouseY, int mouseButton, IUIElement owner, IUIElement element, IFocusedUIElement before)
    {
        if (clickLogs >= 200)
        {
            return;
        }

        clickLogs++;

        System.out.println("[BBS-CLICK] at " + mouseX + "," + mouseY + " btn=" + mouseButton
            + " owner=" + bbs$describe(owner)
            + " consumed=" + bbs$describe(element)
            + " focus " + bbs$describe(before) + "->" + bbs$describe(this.context.activeElement));

        this.bbs$logHit(mouseX, mouseY);
    }

    private static String bbs$describe(Object element)
    {
        if (element == null)
        {
            return "none";
        }

        String name = element.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(element));

        /* Saying whether the element that took the click is a container is what separates "a real
         * widget claimed this click" from "a pane claimed it on its way back out" at a glance. */
        return element instanceof UIElement ui && ui.isContainer() ? name + "{container}" : name;
    }

    /**
     * Report every element whose rectangle contains the click, in tree order (a parent before its
     * children; siblings are dispatched in reverse of the order printed here), capped so one click
     * cannot flood the log.
     */
    private void bbs$logHit(int mouseX, int mouseY)
    {
        StringBuilder builder = new StringBuilder("[BBS-HIT] at ").append(mouseX).append(',').append(mouseY);

        this.bbs$collectHits(this.root, mouseX, mouseY, builder, new int[]{0});

        System.out.println(builder);

        this.bbs$logFields();
    }

    private void bbs$collectHits(UIElement element, int mouseX, int mouseY, StringBuilder builder, int[] counter)
    {
        for (IUIElement child : element.getChildren())
        {
            if (counter[0] >= 12)
            {
                return;
            }

            if (!(child instanceof UIElement ui) || !ui.isEnabled() || !ui.area.isInside(mouseX, mouseY))
            {
                continue;
            }

            counter[0] += 1;

            builder.append(" <").append(bbs$describe(ui)).append(' ').append(bbs$describeArea(ui.area)).append('>');

            this.bbs$collectHits(ui, mouseX, mouseY, builder, counter);
        }
    }

    /** How many times the text-field inventory is dumped (see bbs$logFields). */
    private static int fieldLogs;

    /**
     * List every text field in the tree with the rectangle it believes it occupies, once, so the
     * click log can be read against where the fields actually are. A field that reports a stale or
     * zero rectangle is the answer to "the click missed the box" without needing a screenshot.
     */
    private void bbs$logFields()
    {
        if (fieldLogs >= 3)
        {
            return;
        }

        fieldLogs += 1;

        StringBuilder builder = new StringBuilder("[BBS-FIELDS]");

        this.bbs$collectFields(this.root, builder, new int[]{0});

        System.out.println(builder);
    }

    private void bbs$collectFields(UIElement element, StringBuilder builder, int[] counter)
    {
        for (IUIElement child : element.getChildren())
        {
            if (counter[0] >= 24)
            {
                return;
            }

            if (!(child instanceof UIElement ui))
            {
                continue;
            }

            String name = ui.getClass().getSimpleName();

            if (name.contains("Textbox") || name.contains("NumericInput") || name.contains("StringInput"))
            {
                counter[0] += 1;

                builder.append(" | ").append(bbs$describe(ui)).append(' ').append(bbs$describeArea(ui.area))
                    .append(ui.isVisible() ? " vis" : " hidden")
                    .append(ui.isEnabled() ? " on" : " off")
                    .append(" parent=").append(bbs$describe(ui.getParent()));
            }

            this.bbs$collectFields(ui, builder, counter);
        }
    }

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton)
    {
        boolean result = false;

        this.context.setMouse(mouseX, mouseY, mouseButton);

        IFocusedUIElement focused = this.context.activeElement;
        IUIElement owner = this.getPointerOwner();
        IUIElement element = null;

        if (owner != null)
        {
            element = owner;
            owner.mouseClicked(this.context);

            this.bbs$logClick(mouseX, mouseY, mouseButton, owner, element, focused);

            return true;
        }

        if (this.root.isEnabled())
        {
            this.context.pushViewport(this.viewport);

            element = this.root.mouseClicked(this.context);

            this.context.popViewport();

            this.unfocusClickedAway(focused, element, mouseButton);

            result = element != null;
        }

        this.bbs$logClick(mouseX, mouseY, mouseButton, owner, element, focused);

        return result;
    }

    /**
     * A left click that landed on anything but the focused element takes the
     * focus away from it.
     *
     * The elements can't decide this on their own: the click stops at the first
     * element that takes it, so a focused field never even hears about a click
     * that landed on a neighbour — clicking empty space in the timeline used to
     * leave a trackpad in text editing forever. Hence the check here, over the
     * whole dispatch, where every click ends up.
     *
     * Compared by element rather than by coordinates on purpose: an element
     * inside a scroll view is laid out in the content's coordinates, so its
     * area can't be tested against the screen mouse from out here. And a click
     * that moved the focus itself is left alone — that new focus is the point
     * of the click, not something to undo.
     *
     * Only the left button: the other two are gestures a field answers itself
     * (middle click negates a trackpad's value), and a right click is on its
     * way to a context menu, which has no business submitting a half typed
     * number behind it.
     */
    private void unfocusClickedAway(IFocusedUIElement focused, IUIElement element, int mouseButton)
    {
        if (focused == null || mouseButton != 0)
        {
            return;
        }

        if (this.context.activeElement != focused || element == focused)
        {
            return;
        }

        if (element instanceof UIElement && ((UIElement) focused).isDescendant((UIElement) element))
        {
            return;
        }

        this.context.unfocus();
    }

    public boolean mouseScrolled(int x, int y, double h, double v)
    {
        boolean result = false;

        this.context.setMouseWheel(x, y, v, h);

        IUIElement owner = this.getPointerOwner();

        if (owner != null)
        {
            owner.mouseScrolled(this.context);

            return true;
        }

        if (this.root.isEnabled())
        {
            this.context.pushViewport(this.viewport);

            IUIElement element = this.root.mouseScrolled(this.context);

            this.context.popViewport();

            result = element != null;
        }

        return result;
    }

    public boolean mouseReleased(int mouseX, int mouseY, int mouseButton)
    {
        boolean result = false;

        this.context.setMouse(mouseX, mouseY, mouseButton);

        IUIElement owner = this.getPointerOwner();

        if (owner != null)
        {
            owner.mouseReleased(this.context);

            return true;
        }

        if (this.root.isEnabled())
        {
            this.context.pushViewport(this.viewport);

            IUIElement element = this.root.mouseReleased(this.context);

            this.context.popViewport();

            result = element != null;
        }

        Gizmo.INSTANCE.stop();

        return result;
    }

    public boolean handleKey(int key, int scanCode, int action, int mods)
    {
        if (action == BBSKeys.GLFW.GLFW_PRESS)
        {
            inputRenderer.keyPressed(this.context, key);
        }

        this.context.setKeyEvent(key, scanCode, action);

        IUIElement element = this.root.keyPressed(this.context);

        if (this.root.isEnabled() && element != null)
        {
            return true;
        }

        if (this.context.isPressed(BBSKeys.GLFW_KEY_ESCAPE))
        {
            this.closeMenu();

            return true;
        }

        return false;
    }

    public void handleTextInput(int key)
    {
        this.bbs$handleTextInputConsumes(key);
    }

    /** How many unclaimed-character reports the diagnostic below will print. */
    private static int textLogs;

    /**
     * A character that no element wanted is not merely lost - it says whether any field was focused
     * when it arrived, and which element held the focus if one did. That is the whole question when
     * typing dies: "the field never got the focus" and "a different element owns the focus" look
     * identical from the outside, and both look identical to a click that never landed either.
     *
     * <p>Only printed when a character is dropped, so normal typing stays silent. Capped because a
     * dead field is hit once per keystroke and would otherwise bury the log again.</p>
     */
    private void bbs$logUnclaimed(int key)
    {
        if (textLogs >= 64)
        {
            return;
        }

        textLogs++;

        IFocusedUIElement focused = this.context.activeElement;

        System.out.println("[BBS-TEXT] unclaimed cp=" + key + " ('" + (char) key + "')"
            + " focus=" + bbs$describe(focused)
            + (focused instanceof UIElement ? " " + bbs$describeArea(((UIElement) focused).area) : "")
            + " rootEnabled=" + this.root.isEnabled());

        /* Typing with nothing focused is also when the field inventory is worth printing: it says
         * where every field sits even if the user never managed to click one. */
        this.bbs$logFields();
    }

    private static String bbs$describeArea(Area area)
    {
        return "area=" + area.x + "," + area.y + " " + area.w + "x" + area.h;
    }

    /**
     * Same as {@link #handleTextInput(int)} but reports whether an element actually consumed the character, so a
     * caller that manufactures typing from {@code keyPress} can cancel the event only when it was really typed into
     * a text box (otherwise letters would stop working as BBS shortcuts).
     */
    public boolean bbs$handleTextInputConsumes(int key)
    {
        this.context.setKeyTyped((char) key);

        if (this.root.isEnabled())
        {
            IUIElement element = this.root.textInput(this.context);

            if (element == null)
            {
                this.bbs$logUnclaimed(key);
            }

            return element != null;
        }

        return false;
    }

    /**
     * This method is called when this screen is about to get closed
     */
    protected void closeMenu()
    {
        /* Closing must not go through setScreenAndShow: that path calls into the screen it is
         * given, and "no screen" is the game itself. The bare Gui setter is the 26.3 equivalent. */
        Minecraft.getInstance().gui.setScreen(null);
    }

    public void closeThisMenu()
    {
        this.closeMenu();
    }

    public void renderMenu(UIRenderingContext context, int mouseX, int mouseY)
    {
        // TODO(1.21.11 render): RenderSystem.depthFunc removed (1.21.5); depth state now lives in the RenderPipeline.

        this.context.resetMatrix();
        this.context.setMouse(mouseX, mouseY);
        this.context.resetCursor();
        InterfaceBlur.beginFrame();

        this.preRenderMenu(context);

        this.context.flushLayout();

        if (this.root.isVisible())
        {
            this.context.reset();
            this.context.pushViewport(this.viewport);

            BBSProfiler.begin(BBSProfiler.Timer.UI_TOTAL);
            this.root.render(this.context);
            BBSProfiler.end(BBSProfiler.Timer.UI_TOTAL);

            /* The collected form thumbnails leave here -- ONE screen-sized picture-in-picture submission
             * for all of them. It has to come AFTER root.render: before that the queue is empty, because
             * the elements only enqueue while rendering. See Miniaturschlange. */
            mchorse.bbs_mod.ui.framework.elements.utils.vorschau.Miniaturschlange.abgeben(
                this.context, this.viewport.w, this.viewport.h);

            this.context.popViewport();
            this.context.postRender();

            /* A second submission because postRender enqueues too: postRender draws what lies above
             * everything, including the keyframe preview (UIKeyframeDopeSheet#postRender), whose
             * FormRenderer#renderUI enqueues into the same queue -- but only after the submission above.
             * Without this line that thumbnail waits for the next frame and is inserted at a place that
             * lies BEFORE the panel background, i.e. it is drawn and immediately painted over.
             * abgeben() is a no-op on an empty queue, so the second call costs nothing. */
            mchorse.bbs_mod.ui.framework.elements.utils.vorschau.Miniaturschlange.abgeben(
                this.context, this.viewport.w, this.viewport.h);

            bbs$reportMiniatur();
        }

        if (this.main.isVisible())
        {
            inputRenderer.render(this, mouseX, mouseY);
        }

        this.context.applyCursor();

        // TODO(1.21.11 render): RenderSystem.depthFunc removed (1.21.5); depth state now lives in the RenderPipeline.
    }

    private static int bbs$miniaturFrames;
    private static long bbs$miniaturTotal;

    /**
     * One line about every two seconds while thumbnails are queued: {@code pip.miniatur=<n>} is how many
     * form previews were queued in that window (0 included, so "the list has no pictures" can be told from
     * "nothing was ever queued").
     */
    private static void bbs$reportMiniatur()
    {
        bbs$miniaturTotal += mchorse.bbs_mod.forms.renderers.FormRenderer.takeQueued();

        if (++bbs$miniaturFrames < 120)
        {
            return;
        }

        System.out.println("[BBS-PREVIEW] pip.miniatur=" + bbs$miniaturTotal + " frames=" + bbs$miniaturFrames);

        bbs$miniaturFrames = 0;
        bbs$miniaturTotal = 0;
    }

    protected void preRenderMenu(UIRenderingContext context)
    {}

    public void startRenderFrame(float tickDelta)
    {}

    public void renderInWorld(LevelRenderContext context)
    {}

    public static class UIRootElement extends UIElement implements IViewport
    {
        private UIContext context;

        public UIRootElement(UIContext context)
        {
            super();

            this.context = context;

            this.markContainer();
        }

        public UIContext getContext()
        {
            return this.context;
        }

        @Override
        public void apply(IViewportStack stack)
        {
            stack.pushViewport(this.area);
        }

        @Override
        public void unapply(IViewportStack stack)
        {
            stack.popViewport();
        }
    }
}
