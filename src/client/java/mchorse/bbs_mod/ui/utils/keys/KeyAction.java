package mchorse.bbs_mod.ui.utils.keys;

import mchorse.bbs_mod.utils.BBSKeys;


public enum KeyAction
{
    PRESSED, RELEASED, REPEAT;

    public static KeyAction get(int action)
    {
        if (action == BBSKeys.GLFW_PRESS)
        {
            return PRESSED;
        }
        else if (action == BBSKeys.GLFW_REPEAT)
        {
            return REPEAT;
        }

        return RELEASED;
    }
}