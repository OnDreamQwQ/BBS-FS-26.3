package mchorse.bbs_mod.ui.utils;

import org.lwjgl.PointerBuffer;

/**
 * 26.3: LWJGL\'s tinyfd artifact is no longer on the client classpath, so the native pickers
 * {@link UIFileDialogs} used are gone. This keeps the same static surface so the call sites stay
 * intact and simply reports "no dialog": a null return is exactly what tinyfd itself returns when
 * it cannot put a window up, and UIFileDialogs already treats that as "callback never fires".
 *
 * Restoring real pickers means a new native bridge (or a screen-space picker), not a rename.
 */
public final class TinyFileDialogs
{
    /* Same sentinel value tinyfd uses for its UTF-8 global; kept only so the setter call reads the
     * way it did before. */
    public static final int tinyfd_winUtf8 = 0x1770;

    private TinyFileDialogs()
    {}

    public static void tinyfd_setGlobalInt(int variable, int value)
    {
        /* no native state to set */
    }

    public static String tinyfd_selectFolderDialog(String title, String defaultPath)
    {
        return null;
    }

    public static String tinyfd_openFileDialog(String title, String defaultPath, PointerBuffer filters, String description, boolean multiple)
    {
        return null;
    }
}
