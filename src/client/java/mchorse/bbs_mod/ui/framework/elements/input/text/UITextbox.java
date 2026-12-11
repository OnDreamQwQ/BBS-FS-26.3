package mchorse.bbs_mod.ui.framework.elements.input.text;
import mchorse.bbs_mod.utils.BBSKeys;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.ITextColoring;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.Patterns;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * GUI text element
 * 
 * This element is a wrapper for the text field class
 */
public class UITextbox extends UIBaseTextbox implements ITextColoring
{
    public static final Predicate<String> FILENAME_PREDICATE = (s) -> Patterns.FILENAME.matcher(s).find();
    public static final Predicate<String> PATH_PREDICATE = (s) -> Patterns.PATH.matcher(s).find();

    public Consumer<String> callback;

    private boolean delayedInput;

    public UITextbox()
    {
        this(null);
    }

    public UITextbox(Consumer<String> callback)
    {
        super();

        this.callback = callback;

        this.border().h(UIConstants.CONTROL_HEIGHT);
    }

    public UITextbox(int maxLength, Consumer<String> callback)
    {
        this(callback);

        this.textbox.setLength(maxLength);
    }

    public UITextbox filename()
    {
        return this.validator(FILENAME_PREDICATE);
    }

    public UITextbox path()
    {
        return this.validator(PATH_PREDICATE);
    }

    public UITextbox validator(Predicate<String> validator)
    {
        this.textbox.setValidator(validator);

        return this;
    }

    public UITextbox background(boolean background)
    {
        this.textbox.setBackground(background);
        this.resize();

        return this;
    }

    public UITextbox placeholder(IKey placeholder)
    {
        this.textbox.setPlaceholder(placeholder);

        return this;
    }

    public UITextbox border()
    {
        this.textbox.setBorder(true);

        return this;
    }

    public UITextbox delayedInput()
    {
        this.delayedInput = true;

        return this;
    }

    public void setText(String text)
    {
        if (text == null)
        {
            text = "";
        }

        this.textbox.setText(text);
        this.textbox.moveCursorToStart();
    }

    @Override
    protected void userInput(String string)
    {
        if (this.callback != null && !this.delayedInput)
        {
            this.callback.accept(string);
        }
    }

    @Override
    public void unfocus(UIContext context)
    {
        super.unfocus(context);

        if (this.callback != null && this.delayedInput)
        {
            this.callback.accept(this.textbox.getText());
        }
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.textbox.setColor(color);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.textbox.area.copy(this.area);

        if (!this.textbox.hasBackground())
        {
            int h = this.textbox.getFont().getHeight();

            this.textbox.area.x += 4;
            this.textbox.area.y += ((this.area.h - h) / 2);
            this.textbox.area.w -= 8;
            this.textbox.area.h = h;
        }
    }

    /* Diagnostic for "the field never takes typing". Three breaks have to be told apart: the click
     * never lands in the field's area (something else swallowed it - see the [BBS-CLICK] line in
     * UIBaseMenu), the click lands but the inner Textbox refuses it, or focus does flip and the
     * character still never arrives. A hit on the field is always reported (there are few of those
     * and each one is evidence); misses are sampled, because a miss only proves that clicks are
     * delivered somewhere. Capped either way so a session cannot bury its own log again. */
    private static int clickLogs;

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        boolean wasFocused = this.textbox.isFocused();
        boolean inside = this.area.isInside(context);
        boolean innerInside = this.textbox.area.isInside(context);

        this.textbox.mouseClicked(context.mouseX, context.mouseY, context.mouseButton);

        boolean nowFocused = this.textbox.isFocused();

        if (wasFocused != nowFocused)
        {
            context.focus(nowFocused ? this : null);
        }

        if (inside || wasFocused != nowFocused)
        {
            if (clickLogs < 200)
            {
                clickLogs++;
                System.out.println("[BBS-TEXT] click hit mx=" + context.mouseX + " my=" + context.mouseY
                    + " btn=" + context.mouseButton
                    + " area=" + this.area.x + "," + this.area.y + "," + this.area.w + "x" + this.area.h
                    + " inner=" + this.textbox.area.x + "," + this.textbox.area.y + "," + this.textbox.area.w + "x" + this.textbox.area.h
                    + " innerInside=" + innerInside
                    + " focus " + wasFocused + "->" + nowFocused
                    + " ctxFocused=" + context.isFocused());
            }
        }
        else if (clickLogs < 20)
        {
            clickLogs++;
            System.out.println("[BBS-TEXT] click miss mx=" + context.mouseX + " my=" + context.mouseY
                + " area=" + this.area.x + "," + this.area.y + "," + this.area.w + "x" + this.area.h);
        }

        return context.mouseButton == 0 && inside;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.textbox.mouseReleased(context.mouseX, context.mouseY, context.mouseButton);

        return super.subMouseReleased(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.isFocused())
        {
            if (context.isPressed(BBSKeys.GLFW_KEY_TAB))
            {
                context.focus(this, Window.isShiftPressed() ? -1 : 1);

                return true;
            }
            else if (context.isPressed(BBSKeys.GLFW_KEY_ESCAPE))
            {
                context.unfocus();

                return true;
            }
            else if (context.isPressed(BBSKeys.GLFW_KEY_ENTER) && this.delayedInput)
            {
                if (this.callback != null)
                {
                    this.callback.accept(this.textbox.getText());
                }

                return true;
            }
        }

        return this.textbox.keyPressed(context);
    }

    @Override
    protected boolean subTextInput(UIContext context)
    {
        return this.isFocused() && this.textbox.textInput(context.getInputCharacter());
    }

    @Override
    public void render(UIContext context)
    {
        this.requestTextCursor(context);
        this.textbox.render(context);

        this.renderLockedArea(context);

        super.render(context);
    }
}
