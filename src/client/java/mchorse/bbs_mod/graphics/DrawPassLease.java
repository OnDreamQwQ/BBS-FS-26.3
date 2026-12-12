package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import java.util.ArrayDeque;
import java.util.Deque;

import java.util.List;
import java.util.function.Supplier;

/** A newly owned pass or a borrowed matching world pass; only the owned pass is closed. */
public final class DrawPassLease implements AutoCloseable
{
    private final RenderPass pass;
    private final boolean owned;
    private final RenderPassDescriptor descriptor;
    private final boolean nativeFormats;
    private final Framebuffer.GlPassBinding glBinding;
    private final boolean scissored;
    private final RenderPass.RenderArea previousScissor;
    private boolean closed;
    private static final ThreadLocal<Deque<DrawPassLease>> stack = ThreadLocal.withInitial(ArrayDeque::new);

    private DrawPassLease(RenderPass pass, boolean owned, RenderPassDescriptor descriptor, boolean nativeFormats,
        RenderPass.RenderArea area, Framebuffer.GlPassBinding glBinding)
    {
        this.pass = pass;
        this.owned = owned;
        this.descriptor = descriptor;
        this.nativeFormats = nativeFormats;
        this.glBinding = glBinding;
        this.scissored = !owned && area != null;
        this.previousScissor = this.scissored ? PassScissorState.get(pass) : null;
        if (this.scissored) PassScissorState.apply(pass, area);
        stack.get().push(this);
    }

    /** Pass-open tally, sampled once a second: the acceptance number for the ModelDrawBatch fix —
     * before it, every BOBJ mesh of every cell opened its own pass; afterwards one pass per model. */
    private static int samplePasses;
    private static int sampleNeu;
    private static long sampleTotal;
    private static long sampleStart = System.currentTimeMillis();
    /** Per-second attribution: 540/s says nothing about WHO opens them; names do. */
    private static final java.util.Map<String, Integer> sampleNamen = new java.util.HashMap<>();

    public static DrawPassLease open(CommandEncoder encoder, Supplier<String> name,
        GpuTextureView color, GpuTextureView depth, RenderPass.RenderArea area)
    {
        samplePasses++;
        sampleTotal++;
        sampleNamen.merge(name.get(), 1, Integer::sum);

        long now = System.currentTimeMillis();

        if (now - sampleStart >= 1000L)
        {
            StringBuilder bau = new StringBuilder();

            sampleNamen.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(6)
                .forEach(e -> bau.append(' ').append(e.getKey()).append('=').append(e.getValue()));

            System.out.println("[BBS-PASS] opens=" + samplePasses + "/s new=" + sampleNeu + " total=" + sampleTotal + " by:" + bau);
            samplePasses = 0;
            sampleNeu = 0;
            sampleNamen.clear();
            sampleStart = now;
        }

        boolean nativeFormats = encoder instanceof FrontendCommandEncoder frontend && frontend.backend() instanceof VulkanCommandEncoder;
        RenderPassDescriptor descriptor = descriptor(name, color, depth, area);
        RenderPass borrowed = NativeDrawPassScope.matching(color, depth);
        if (borrowed != null)
        {
            return new DrawPassLease(borrowed, false, descriptor, nativeFormats, area, null);
        }
        if (NativeDrawPassScope.active())
            throw new IllegalStateException("BBS draws to another framebuffer must be prepared outside the active native world pass"
                + " (draw " + NativeDrawPassScope.beschreiben(color, depth) + ", world pass " + NativeDrawPassScope.aktivBeschreiben() + ")");
        RenderPassDescriptor framebuffer = Framebuffer.descriptorFor(name.get(), color, depth, area);
        if (framebuffer != null) descriptor = framebuffer;
        boolean gl = encoder instanceof FrontendCommandEncoder frontend
            && frontend.backend().getClass().getName().equals("com.mojang.renderpearl.backend.opengl.GlCommandEncoder");
        Framebuffer.GlPassBinding glBinding = gl ? Framebuffer.glPassBindingFor(color, depth) : null;
        sampleNeu++;
        RenderPass created;
        try { created = encoder.createRenderPass(descriptor); }
        catch (RuntimeException | Error failure)
        {
            if (glBinding != null) glBinding.restore();
            throw failure;
        }
        if (glBinding != null) glBinding.bind();
        return new DrawPassLease(created, true, descriptor, nativeFormats, null, glBinding);
    }

    public static DrawPassLease borrowExisting(RenderPass pass, GpuTextureView color, GpuTextureView depth)
    {
        RenderPassDescriptor descriptor = Framebuffer.descriptorFor("bbs-shared", color, depth, null);
        if (descriptor == null) descriptor = descriptor(() -> "bbs-shared", color, depth, null);
        return new DrawPassLease(pass, false, descriptor, false, null, null);
    }

    private static RenderPassDescriptor descriptor(Supplier<String> name, GpuTextureView color,
        GpuTextureView depth, RenderPass.RenderArea area)
    {
        RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(name).withColorAttachment(color);
        if (depth != null) builder.withDepthAttachment(depth);
        if (area != null) builder.withRenderArea(area);
        return builder.build();
    }

    public RenderPipeline pipeline(RenderPipeline original)
    {
        if (!(this.pass instanceof FrontendRenderPass)) return original;

        /* Ref {bbs244} DrawPassLease:88-94 is character for character the same branch, so the
         * conversion is not a port invention and stays. What was missing is visibility: when the
         * target formats differ from the pipeline's, this silently hands the draw a variant, and a
         * variant that is wrong looks exactly like "model drawn nowhere". One line per distinct
         * shape, at most eight, names the formats and whether a variant was produced at all. */
        List<com.mojang.renderpearl.api.GpuFormat> formate = this.descriptor.colorAttachments().stream()
            .map(a -> a == null ? null : a.textureView().texture().getFormat()).toList();
        RenderPipeline umgerechnet = this.nativeFormats
            ? NativeTargetPipeline.forAttachments(original, this.descriptor)
            : NativeTargetPipeline.forFormats(original, formate);

        mchorse.bbs_mod.forms.WorldProbe.zeile("pipeline nativ=" + this.nativeFormats
            + " formats=" + formate
            + " original=" + DrawPassLease.name(original)
            + " variant=" + (umgerechnet == original ? "same-definition" : DrawPassLease.name(umgerechnet)));

        return umgerechnet;
    }

    private static String name(Object pipeline)
    {
        return pipeline == null ? "null" : pipeline.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(pipeline));
    }

    public RenderPass pass()
    {
        return this.pass;
    }

    @Override
    public void close()
    {
        if (this.closed) return;
        if (stack.get().peek() != this) throw new IllegalStateException("DrawPassLease scopes closed out of order");
        stack.get().pop(); this.closed = true;
        if (this.owned)
        {
            try { this.pass.close(); }
            finally { if (this.glBinding != null) this.glBinding.restore(); }
        }
        else if (this.scissored) PassScissorState.apply(this.pass, this.previousScissor);
    }
}
