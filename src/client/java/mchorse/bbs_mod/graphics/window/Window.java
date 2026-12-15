package mchorse.bbs_mod.graphics.window;

import com.mojang.blaze3d.platform.InputConstants;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.client.KeyboardHandler;
/**
 * 26.3 输入/剪贴板适配层。
 *
 * <p>MC 26.3 移除了 LWJGL 的 GLFW（窗口改由 SDL + renderpearl 驱动），
 * 原来的 {@code GLFW.glfwSetCursorPos/glfwSetInputMode/glfwGetClipboardString}
 * 这些调用全部不存在了。这里把能对上的能力接到 26.3 的公开 API 上，
 * 对不上的（光标位置、光标形状、光标隐藏）退化为空实现——它们只影响
 * BBS 自己绘制的鼠标指针，不影响编辑/回放功能。</p>
 */
public class Window
{
    private static int verticalScroll;
    private static long lastScroll;

    private static final Set<Object> cursorHolders = new HashSet<>();

    public static long getWindow()
    {
        return Minecraft.getInstance().getWindow().handle();
    }

    public static void setVerticalScroll(int scroll)
    {
        verticalScroll = scroll;
        lastScroll = System.currentTimeMillis();
    }

    public static int getVerticalScroll()
    {
        if (lastScroll + 5 < System.currentTimeMillis())
        {
            return 0;
        }

        return verticalScroll;
    }

    public static boolean isMouseButtonPressed(int mouse)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.mouseHandler == null)
        {
            return false;
        }

        return switch (mouse)
        {
            case 0 -> mc.mouseHandler.isLeftPressed();
            case 1 -> mc.mouseHandler.isRightPressed();
            case 2 -> mc.mouseHandler.isMiddlePressed();
            default -> false;
        };
    }

    public static boolean isCtrlPressed()
    {
        return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL);
    }

    public static boolean isShiftPressed()
    {
        return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
    }

    public static boolean isAltPressed()
    {
        return InputConstants.isKeyDown(InputConstants.KEY_LALT);
    }

    public static boolean isKeyPressed(int key)
    {
        /* BBS stores GLFW codes (W = 87), the engine expects the value of its own key constants, which on
         * 26.3 is an SDL scancode. Try the translated scan code first, then the raw value, so combos saved
         * before the switch (and any code that already lives in the engine's space) keep working. Without
         * the first half every BBS shortcut - including the film editor's flight toggle - silently never
         * matched a physical key. */
        int scancode = mchorse.bbs_mod.ui.utils.keys.SdlInput.toScancode(key);

        if (scancode != 0 && InputConstants.isKeyDown(scancode))
        {
            return true;
        }

        return InputConstants.isKeyDown(key);
    }

    public static String getClipboard()
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.keyboardHandler == null)
        {
            return "";
        }

        String string = mc.keyboardHandler.getClipboard();

        return string == null ? "" : string;
    }

    public static MapType getClipboardMap()
    {
        return DataToString.mapFromString(getClipboard());
    }

    /**
     * Get a data map from clipboard with verification key.
     */
    public static MapType getClipboardMap(String verificationKey)
    {
        MapType data = DataToString.mapFromString(getClipboard());

        return data != null && data.getBool(verificationKey) ? data : null;
    }

    public static ListType getClipboardList()
    {
        return DataToString.listFromString(getClipboard());
    }

    public static void setClipboard(String string)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.keyboardHandler == null)
        {
            return;
        }

        /* 26.3 的 KeyboardHandler 直接收 String，长文本不再需要手工 UTF-8 编码到 ByteBuffer */
        mc.keyboardHandler.setClipboard(string == null ? "" : string);
    }

    public static void setClipboard(BaseType data)
    {
        if (data != null)
        {
            setClipboard(DataToString.toString(data, true));
        }
    }

    /**
     * Save given data to clipboard with a verification key that could be
     * used in {@link #getClipboardMap(String)} to decode data.
     */
    public static void setClipboard(MapType data, String verificationKey)
    {
        if (data != null)
        {
            data.putBool(verificationKey, true);
        }

        setClipboard(data);
    }

    public static void moveCursor(int x, int y)
    {
        /* 26.3: GLFW.glfwSetCursorPos 已不存在，光标位置由 SDL 驱动，这里不再干预 */
    }

    /**
     * Who is holding the pointer hidden. The mouse is an input rather than a cursor for more
     * than one thing - a driven actor, the flight camera's free look - and they can want it at
     * the same time, so each asks by its own key and the pointer only comes back once the last
     * of them has let go.
     */
    public static void setCursorHidden(Object holder, boolean hidden)
    {
        if (hidden)
        {
            cursorHolders.add(holder);
        }
        else
        {
            cursorHolders.remove(holder);
        }

        /* 26.3: 光标显示/隐藏由 Minecraft/操作系统接管，GLFW 输入模式接口已移除 */
    }

    public static void setStandardCursor(int shape)
    {
        /* 26.3: 标准光标形状接口已移除（原本是 GLFW 的 hand/arrow 等光标） */
    }

    public static void resetCursor()
    {
        /* 26.3: 同上 */
    }
}
