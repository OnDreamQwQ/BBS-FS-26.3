package mchorse.bbs_mod.utils;

public final class BBSKeys
{
    public static final int GLFW_KEY_0 = 48;
    public static final int GLFW_KEY_1 = 49;
    public static final int GLFW_KEY_2 = 50;
    public static final int GLFW_KEY_3 = 51;
    public static final int GLFW_KEY_4 = 52;
    public static final int GLFW_KEY_5 = 53;
    public static final int GLFW_KEY_6 = 54;
    public static final int GLFW_KEY_7 = 55;
    public static final int GLFW_KEY_8 = 56;
    public static final int GLFW_KEY_9 = 57;
    public static final int GLFW_KEY_A = 65;
    public static final int GLFW_KEY_B = 66;
    public static final int GLFW_KEY_BACKSLASH = 92;
    public static final int GLFW_KEY_BACKSPACE = 259;
    public static final int GLFW_KEY_C = 67;
    public static final int GLFW_KEY_COMMA = 44;
    public static final int GLFW_KEY_D = 68;
    public static final int GLFW_KEY_DELETE = 261;
    public static final int GLFW_KEY_DOWN = 264;
    public static final int GLFW_KEY_E = 69;
    public static final int GLFW_KEY_END = 269;
    public static final int GLFW_KEY_ENTER = 257;
    public static final int GLFW_KEY_EQUAL = 61;
    public static final int GLFW_KEY_ESCAPE = 256;
    public static final int GLFW_KEY_F = 70;
    public static final int GLFW_KEY_F1 = 290;
    public static final int GLFW_KEY_F10 = 299;
    public static final int GLFW_KEY_F2 = 291;
    public static final int GLFW_KEY_F3 = 292;
    public static final int GLFW_KEY_F4 = 293;
    public static final int GLFW_KEY_F5 = 294;
    public static final int GLFW_KEY_F6 = 295;
    public static final int GLFW_KEY_F7 = 296;
    public static final int GLFW_KEY_F8 = 297;
    public static final int GLFW_KEY_F9 = 298;
    public static final int GLFW_KEY_G = 71;
    public static final int GLFW_KEY_GRAVE_ACCENT = 96;
    public static final int GLFW_KEY_H = 72;
    public static final int GLFW_KEY_HOME = 268;
    public static final int GLFW_KEY_I = 73;
    public static final int GLFW_KEY_J = 74;
    public static final int GLFW_KEY_K = 75;
    public static final int GLFW_KEY_KP_0 = 320;
    public static final int GLFW_KEY_KP_5 = 325;
    public static final int GLFW_KEY_KP_9 = 329;
    public static final int GLFW_KEY_KP_DECIMAL = 330;
    public static final int GLFW_KEY_KP_DIVIDE = 331;
    public static final int GLFW_KEY_KP_ENTER = 335;
    public static final int GLFW_KEY_KP_SUBTRACT = 333;
    public static final int GLFW_KEY_L = 76;
    public static final int GLFW_KEY_LAST = 348;
    public static final int GLFW_KEY_LEFT = 263;
    public static final int GLFW_KEY_LEFT_ALT = 342;
    public static final int GLFW_KEY_LEFT_BRACKET = 91;
    public static final int GLFW_KEY_LEFT_CONTROL = 341;
    public static final int GLFW_KEY_LEFT_SHIFT = 340;
    public static final int GLFW_KEY_M = 77;
    public static final int GLFW_KEY_MINUS = 45;
    public static final int GLFW_KEY_N = 78;
    public static final int GLFW_KEY_O = 79;
    public static final int GLFW_KEY_P = 80;
    public static final int GLFW_KEY_PAGE_DOWN = 267;
    public static final int GLFW_KEY_PAGE_UP = 266;
    public static final int GLFW_KEY_PERIOD = 46;
    public static final int GLFW_KEY_Q = 81;
    public static final int GLFW_KEY_R = 82;
    public static final int GLFW_KEY_RIGHT = 262;
    public static final int GLFW_KEY_RIGHT_ALT = 346;
    public static final int GLFW_KEY_RIGHT_BRACKET = 93;
    public static final int GLFW_KEY_RIGHT_CONTROL = 345;
    public static final int GLFW_KEY_RIGHT_SHIFT = 344;
    public static final int GLFW_KEY_S = 83;
    public static final int GLFW_KEY_SLASH = 47;
    public static final int GLFW_KEY_SPACE = 32;
    public static final int GLFW_KEY_T = 84;
    public static final int GLFW_KEY_TAB = 258;
    public static final int GLFW_KEY_U = 85;
    public static final int GLFW_KEY_UNKNOWN = -1;
    public static final int GLFW_KEY_UP = 265;
    public static final int GLFW_KEY_V = 86;
    public static final int GLFW_KEY_W = 87;
    public static final int GLFW_KEY_X = 88;
    public static final int GLFW_KEY_Y = 89;
    public static final int GLFW_KEY_Z = 90;

    /* 26.3: GLFW 动作/鼠标键常量（GLFW 标准值）。LWJGL 的 glfw 库不再是客户端依赖，
     * 这些值原本由 org.lwjgl.glfw.GLFW 提供，这里就地给出，避免任何 lwjgl 引用。 */
    public static final int GLFW_RELEASE = 0;
    public static final int GLFW_PRESS = 1;
    public static final int GLFW_REPEAT = 2;
    public static final int GLFW_MOUSE_BUTTON_LEFT = 0;
    public static final int GLFW_MOUSE_BUTTON_RIGHT = 1;
    public static final int GLFW_MOUSE_BUTTON_MIDDLE = 2;
    public static final int GLFW_MOUSE_BUTTON_LAST = 7;

    /** 兼容旧写法 {@code BBSKeys.GLFW.GLFW_PRESS}。 */
    public static final class GLFW
    {
        public static final int GLFW_RELEASE = 0;
        public static final int GLFW_PRESS = 1;
        public static final int GLFW_REPEAT = 2;
    }

    /* 26.3: 光标形状常量（GLFW 标准值） */
    public static final int GLFW_ARROW_CURSOR = 0x00036001;
    public static final int GLFW_IBEAM_CURSOR = 0x00036002;
    public static final int GLFW_CROSSHAIR_CURSOR = 0x00036003;
    public static final int GLFW_HAND_CURSOR = 0x00036004;
    public static final int GLFW_HRESIZE_CURSOR = 0x00036005;
    public static final int GLFW_VRESIZE_CURSOR = 0x00036006;
    public static final int GLFW_RESIZE_NWSE_CURSOR = 0x00036008;
    public static final int GLFW_RESIZE_NESW_CURSOR = 0x00036009;
}
