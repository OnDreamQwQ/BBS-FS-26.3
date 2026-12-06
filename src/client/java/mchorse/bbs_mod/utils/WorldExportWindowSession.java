package mchorse.bbs_mod.utils;

/**
 * 26.3 port stub.
 *
 * <p>The 1.21.11 version resized/maximised the OS window through GLFW while an offline world-video
 * export ran. 26.3 moved window handling off GLFW (and off the places this class poked at), so the
 * window dance is retired: the export still runs, the window just keeps its size.</p>
 */
public class WorldExportWindowSession
{
    public void begin(int width, int height)
    {}

    public void clear()
    {}

    public void restore()
    {}
}
