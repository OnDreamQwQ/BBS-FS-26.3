package mchorse.bbs_mod.ui.framework.elements.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.forms.CustomVertexConsumerProvider;
import org.joml.Matrix4f;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import net.minecraft.client.gui.font.FontManager;
public class FontRenderer
{
    /** What the interface has always stepped lines by with the default font. */
    public static final int DEFAULT_LINE_HEIGHT = 12;
    /** {@code Font#fontHeight} is a constant for every font in 26.3. */
    private static final int VANILLA_FONT_HEIGHT = 9;

    private Font renderer;

    /**
     * The font's id inside vanilla's font sets, which world text names through
     * {@code Style#withFont}. {@code null} means the default font — 26.3 passes a
     * {@link net.minecraft.network.chat.FontDescription} here, not a resource id.
     */
    public net.minecraft.network.chat.FontDescription description;

    /**
     * {@link Font#fontHeight} is a constant 9 whichever font is drawing, so
     * a custom font has to bring its own metrics along - see
     * {@link mchorse.bbs_mod.fonts.FontManager}.
     */
    private int height;
    private int lineHeight = DEFAULT_LINE_HEIGHT;

    public static List<String> wrap(Font renderer, String string, int width)
    {
        return renderer.split(Component.literal(string), width).stream().map((ot) ->
        {
            StringBuilder builder = new StringBuilder();
            StyleHolder holder = new StyleHolder(Style.EMPTY);

            ot.accept((a, b, c) ->
            {
                if (!Objects.equals(b, holder.style))
                {
                    styleToString(builder, b);

                    holder.style = b;
                }

                builder.appendCodePoint(c);

                return true;
            });

            return builder.toString();
        }).collect(Collectors.toList());
    }

    private static void styleToString(StringBuilder b, Style style)
    {
        /* Ew... */
        if (!style.isEmpty())
        {
            b.append("\u00A7r");
        }

        if (style.getColor() != null)
        {
            switch (style.getColor().serialize())
            {
                case "black": b.append("\u00A70"); break;
                case "dark_blue": b.append("\u00A71"); break;
                case "dark_green": b.append("\u00A72"); break;
                case "dark_aqua": b.append("\u00A73"); break;
                case "dark_red": b.append("\u00A74"); break;
                case "dark_purple": b.append("\u00A75"); break;
                case "gold": b.append("\u00A76"); break;
                case "gray": b.append("\u00A77"); break;
                case "dark_gray": b.append("\u00A78"); break;
                case "blue": b.append("\u00A79"); break;
                case "green": b.append("\u00A7a"); break;
                case "aqua": b.append("\u00A7b"); break;
                case "red": b.append("\u00A7c"); break;
                case "light_purple": b.append("\u00A7d"); break;
                case "yellow": b.append("\u00A7e"); break;
                case "white": b.append("\u00A7f"); break;
            }
        }

        if (style.isObfuscated()) b.append("\u00A7k");
        if (style.isBold()) b.append("\u00A7l");
        if (style.isStrikethrough()) b.append("\u00A7m");
        if (style.isUnderlined()) b.append("\u00A7n");
        if (style.isItalic()) b.append("\u00A7o");
    }

    /**
     * BBS height/line height are BBS metrics, not Minecraft's: {@code Font} exposes no per-font
     * height (26.3 keeps a constant 9 for every font), so the historical "font height - 2" of the
     * vanilla metrics stays here. {@link mchorse.bbs_mod.fonts.FontManager} overrides both numbers
     * for real custom fonts via the three-argument overload.
     */
    public void setRenderer(Font renderer)
    {
        if (renderer == null)
        {
            return;
        }

        this.setRenderer(renderer, VANILLA_FONT_HEIGHT - 2, DEFAULT_LINE_HEIGHT);
    }

    /**
     * The default UI renderer is asked for metrics before any resource reload has run
     * ({@code DashboardWarmup} builds textboxes on the first tick), which is a null dereference if
     * the field is read directly. Fall back to the client font so early UI gets sane metrics.
     */
    private Font renderer()
    {
        if (this.renderer == null)
        {
            Font fallback = Minecraft.getInstance().font;

            if (fallback != null)
            {
                this.setRenderer(fallback);
            }
        }

        return this.renderer;
    }

    public void setRenderer(Font renderer, int height, int lineHeight)
    {
        this.renderer = renderer;
        this.height = height;
        this.lineHeight = lineHeight;
    }

    public Font getRenderer()
    {
        return this.renderer;
    }

    /**
     * 26.3 has no TextRenderer: text is prepared by Font.prepareText and the resulting
     * PreparedText hands out TextRenderables, each rendering itself into the VertexConsumer of
     * its own render type. This bridges that back to the old call shape the codebase uses.
     */
    public void draw(String text, float x, float y, int color, boolean shadow, Matrix4f pose,
        CustomVertexConsumerProvider consumers, Font.DisplayMode mode, int backgroundColor, int packedLight)
    {
        Font.PreparedText prepared = this.renderer().prepareText(text, x, y, color, shadow, backgroundColor);

        prepared.visit(new Font.GlyphVisitor()
        {
            public void acceptRenderable(TextRenderable renderable)
            {
                VertexConsumer buffer = consumers.getBuffer(renderable.renderType(mode));

                renderable.render(pose, buffer, packedLight, false);
            }

            public void acceptGlyph(TextRenderable.Styled glyph)
            {
                this.acceptRenderable(glyph);
            }

            public void acceptEffect(TextRenderable effect)
            {
                this.acceptRenderable(effect);
            }
        });
    }

    public void draw(String text, int x, int y, int color, boolean shadow, Matrix4f pose,
        CustomVertexConsumerProvider consumers, Font.DisplayMode mode, int backgroundColor, int packedLight)
    {
        this.draw(text, (float) x, (float) y, color, shadow, pose, consumers, mode, backgroundColor, packedLight);
    }

    public int getWidth(String string)
    {
        return this.renderer().width(string);
    }

    public int getHeight()
    {
        return this.height;
    }

    /** How far apart the baselines of two lines of this font sit. */
    public int getLineHeight()
    {
        return this.lineHeight;
    }

    public List<String> wrap(String string, int width)
    {
        return wrap(this.renderer, string, width);
    }

    public String limitToWidth(String str, int width)
    {
        return limitToWidth(str, "...", width);
    }

    public String limitToWidth(String str, String suffix, int width)
    {
        if (str.isEmpty())
        {
            return str;
        }

        int w = this.renderer().width(str);

        if (w < width)
        {
            return str;
        }

        int sw = this.renderer().width(suffix);
        int i = str.length() - 1;

        while (w + sw >= width && i > 0)
        {
            w -= this.renderer().width(String.valueOf(str.charAt(i)));
            i -= 1;
        }

        str = str.substring(0, i);

        return str.isEmpty() ? str : str + suffix;
    }

    private static class StyleHolder
    {
        public Style style;

        public StyleHolder(Style style)
        {
            this.style = style;
        }
    }
}