package mchorse.bbs_mod.graphics;

/**
 * Pool whose produce-step is fixed to {@link FormFramebuffer}, so a cast from {@link #get(int, int)}
 * to {@code FormFramebuffer} is sound: this pool never creates a bare {@link Framebuffer}.
 *
 * <p>Kept separate instead of making {@link FramebufferPool} generic because the base class is the
 * BBS2 implementation and should stay comparable to upstream; only the factory differs.</p>
 */
public class FormFramebufferPool extends FramebufferPool
{
    @Override
    protected Framebuffer create(int width, int height)
    {
        return new FormFramebuffer(width, height);
    }
}
