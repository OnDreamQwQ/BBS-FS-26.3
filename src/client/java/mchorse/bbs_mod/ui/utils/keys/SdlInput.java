package mchorse.bbs_mod.ui.utils.keys;

import java.util.Arrays;

/**
 * Bridge between the identifiers 26.3 hands to a {@code Screen} and the GLFW codes BBS's UI was
 * written against.
 *
 * <p>26.3 does not deliver GLFW key/button numbers any more: {@code KeyEvent.key()} carries an
 * SDL scancode and {@code MouseButtonEvent.button()} carries an SDL button index (left = 1,
 * middle = 2, right = 3). BBS compares against {@code BBSKeys.GLFW_*} constants (left = 0,
 * right = 1, ESC = 256, ...), so both have to be translated at the screen boundary. Without this
 * the symptoms are all silent: left clicks arrive as button 1 and get treated as right clicks
 * (buttons in the dashboard stop reacting, the colour picker never starts dragging), and ESC
 * arrives as scancode 41, which no {@code isPressed(256)} check ever matches, so the screen
 * cannot be closed.</p>
 *
 * <p>Table transcribed from bbs 3.0-beta-10-26.3's {@code mchorse/bbs_mod/ui/utils/keys/SdlInput}
 * so the mapping stays identical to the implementation that is known to work against 26.3.</p>
 */
public final class SdlInput
{
    private static final int SDL_SCANCODES = 512;
    private static final int SDL_KP_DECIMAL = 220;

    private static final int[] FROM_SDL = new int[SDL_SCANCODES];
    private static final int[] TO_SDL = new int[349];

    private static void map(int scancode, int key)
    {
        FROM_SDL[scancode] = key;
        TO_SDL[key] = scancode;
    }

    public static int toKey(int scancode)
    {
        return scancode >= 0 && scancode < FROM_SDL.length ? FROM_SDL[scancode] : -1;
    }

    public static int toScancode(int key)
    {
        return key >= 0 && key < TO_SDL.length ? TO_SDL[key] : 0;
    }

    public static int toButton(int button)
    {
        return switch (button)
        {
            case 1 -> 0;
            case 2 -> 2;
            case 3 -> 1;
            default -> button - 1;
        };
    }

    public static int toSdlButton(int button)
    {
        return switch (button)
        {
            case 0 -> 1;
            case 1 -> 3;
            case 2 -> 2;
            default -> button + 1;
        };
    }

    public static int toModifiers(int modifiers)
    {
        int result = 0;

        if ((modifiers & 3) != 0)
        {
            result |= 1;
        }

        if ((modifiers & 192) != 0)
        {
            result |= 2;
        }

        if ((modifiers & 768) != 0)
        {
            result |= 4;
        }

        if ((modifiers & 3072) != 0)
        {
            result |= 8;
        }

        if ((modifiers & 8192) != 0)
        {
            result |= 16;
        }

        if ((modifiers & 4096) != 0)
        {
            result |= 32;
        }

        return result;
    }

    private SdlInput()
    {}

    static
    {
        Arrays.fill(FROM_SDL, -1);
        Arrays.fill(TO_SDL, 0);

        for (int i = 0; i < 26; i++)
        {
            map(4 + i, 65 + i);
        }

        for (int i = 0; i < 9; i++)
        {
            map(30 + i, 49 + i);
            map(89 + i, 321 + i);
        }

        for (int i = 0; i < 12; i++)
        {
            map(58 + i, 290 + i);
            map(104 + i, 302 + i);
        }

        map(39, 48);
        map(40, 257);
        map(41, 256);
        map(42, 259);
        map(43, 258);
        map(44, 32);
        map(45, 45);
        map(46, 61);
        map(47, 91);
        map(48, 93);
        map(49, 92);
        map(51, 59);
        map(52, 39);
        map(53, 96);
        map(54, 44);
        map(55, 46);
        map(56, 47);
        map(57, 280);
        map(70, 283);
        map(71, 281);
        map(72, 284);
        map(73, 260);
        map(74, 268);
        map(75, 266);
        map(76, 261);
        map(77, 269);
        map(78, 267);
        map(79, 262);
        map(80, 263);
        map(81, 264);
        map(82, 265);
        map(83, 282);
        map(84, 331);
        map(85, 332);
        map(86, 333);
        map(87, 334);
        map(88, 335);
        map(98, 320);
        map(99, 330);
        map(100, 161);
        map(101, 348);
        map(103, 336);
        map(224, 341);
        map(225, 340);
        map(226, 342);
        map(227, 343);
        map(228, 345);
        map(229, 344);
        map(230, 346);
        map(231, 347);
        FROM_SDL[SDL_KP_DECIMAL] = 330;
    }

    /** SDL's shift bit covers both shift keys ({@code LEFT|RIGHT} = 0x3). */
    public static boolean isShift(int modifiers)
    {
        return (modifiers & 3) != 0;
    }

    /**
     * Translate a raw SDL scancode into the character it types, or {@code 0} when the key does not produce text.
     *
     * <p>26.3 never called {@code Screen.charTyped} nor {@code KeyboardHandler.textInput} for a BBS screen in any
     * observed session (40 {@code keyPress} events, zero of either), so typing has to be derived here: the physical
     * layout is the SDL one (4..29 = A..Z, 30..39 = 1..0, 44 = space, 45..56 = punctuation), and the shift state comes
     * from {@code KeyEvent.modifiers()}.</p>
     */
    public static int charFromScancode(int scancode, int modifiers)
    {
        boolean shift = isShift(modifiers);

        if (scancode >= 4 && scancode <= 29)
        {
            char c = (char) ('a' + scancode - 4);
            return shift ? Character.toUpperCase(c) : c;
        }

        if (scancode >= 30 && scancode <= 38)
        {
            char[] plain = "123456789".toCharArray();
            char[] shifted = "!@#$%^&*(".toCharArray();

            return shift ? shifted[scancode - 30] : plain[scancode - 30];
        }

        if (scancode == 39) return shift ? ')' : '0';

        switch (scancode)
        {
            case 44: return ' ';
            case 45: return shift ? '_' : '-';
            case 46: return shift ? '+' : '=';
            case 47: return shift ? '{' : '[';
            case 48: return shift ? '}' : ']';
            case 49: return shift ? '|' : '\\';
            case 51: return shift ? ':' : ';';
            case 52: return shift ? '"' : '\'';
            case 53: return shift ? '~' : '`';
            case 54: return shift ? '<' : ',';
            case 55: return shift ? '>' : '.';
            case 56: return shift ? '?' : '/';
            default: break;
        }

        if (scancode >= 89 && scancode <= 97) return (char) ('1' + scancode - 89);
        if (scancode == 98) return '0';

        return 0;
    }
}
