package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A native pass that is already open and the targets it actually renders into. This scope never
 * owns or closes a pass; it only lets {@link DrawPassLease#open} recognise "the pass the engine
 * already opened for these targets" and borrow it instead of creating a second one.
 *
 * <p>The stack exists because the engine's own passes are registered too (see
 * {@code FrontendCommandEncoderMixin}): the world pass is open while BBS draws gizmos, model-block
 * bounds and {@code renderInWorld} content. Without that registration {@code matching()} always
 * returned null in the world phase, so every immediate draw tried {@code createRenderPass} and hit
 * "Close the existing render pass before creating a new one!".</p>
 */
public final class NativeDrawPassScope implements AutoCloseable
{
    private static final Deque<NativeDrawPassScope> stack = new ArrayDeque<>();
    private final RenderPass pass;
    private final GpuTextureView color;
    private final GpuTextureView depth;
    /** True when the depth attachment is unknown (engine passes only expose "has depth"). */
    private final boolean depthWildcard;
    private final String herkunft;

    private NativeDrawPassScope(RenderPass pass, GpuTextureView color, GpuTextureView depth,
        boolean depthWildcard, String herkunft)
    {
        this.pass = java.util.Objects.requireNonNull(pass);
        this.color = java.util.Objects.requireNonNull(color);
        this.depth = depth;
        this.depthWildcard = depthWildcard;
        this.herkunft = herkunft;
    }

    /** Caller supplies the attachments used to create this pass, not a guessed global FBO. */
    public static NativeDrawPassScope enter(RenderPass pass, GpuTextureView color, GpuTextureView depth)
    {
        RenderSystem.assertOnRenderThread();
        NativeDrawPassScope scope = new NativeDrawPassScope(pass, color, depth, false, "bbs");

        stack.push(scope);

        return scope;
    }

    /**
     * Registers a pass the engine created for itself. The depth view is not readable from
     * {@code FrontendRenderPass} (it only reports whether one exists), so a null depth is treated as
     * "same colour target, depth irrelevant" when matching.
     */
    public static void merken(RenderPass pass, GpuTextureView color, GpuTextureView depth, String herkunft)
    {
        if (pass == null || color == null)
        {
            return;
        }

        stack.push(new NativeDrawPassScope(pass, color, depth, true, herkunft));
    }

    /** Drops the registration of a pass the engine closed itself. */
    public static void vergessen(RenderPass pass)
    {
        if (stack.isEmpty())
        {
            return;
        }

        /* Normally LIFO: the closed pass is on top. Anything above it belongs to scopes that outlived
         * their pass (an aborted draw), so drop those too rather than leaking registrations forever. */
        while (!stack.isEmpty())
        {
            NativeDrawPassScope oben = stack.pop();

            if (oben.pass == pass)
            {
                return;
            }
        }
    }

    public static boolean active()
    {
        return !stack.isEmpty();
    }

    /** Null means another target (or no existing pass); caller must prepare a separate draw. */
    public static RenderPass matching(GpuTextureView color, GpuTextureView depth)
    {
        for (NativeDrawPassScope scope : stack)
        {
            if (same(scope.color, color) && (scope.depthWildcard || same(scope.depth, depth)))
            {
                return scope.pass;
            }
        }

        return null;
    }

    /** Labels of a colour/depth pair, for refusals that would otherwise not say which targets differ. */
    public static String beschreiben(GpuTextureView color, GpuTextureView depth)
    {
        return name(color) + " + " + name(depth);
    }

    public static String aktivBeschreiben()
    {
        NativeDrawPassScope top = stack.peek();

        return top == null ? "none" : (top.herkunft + ": " + beschreiben(top.color, top.depth));
    }

    private static String name(GpuTextureView view)
    {
        return view == null ? "null" : view.texture().getLabel() + " " + view.texture().getWidth(0) + "x" + view.texture().getHeight(0);
    }

    private static boolean same(GpuTextureView a, GpuTextureView b)
    {
        return a == b || a != null && b != null && a.texture() == b.texture()
            && a.baseMipLevel() == b.baseMipLevel() && a.mipLevels() == b.mipLevels();
    }

    @Override
    public void close()
    {
        RenderSystem.assertOnRenderThread();
        if (stack.peek() != this) throw new IllegalStateException("Native BBS pass scopes closed out of order");
        stack.pop();
    }
}
