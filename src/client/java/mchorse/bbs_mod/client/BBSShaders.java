package mchorse.bbs_mod.client;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;

import com.mojang.renderpearl.backend.opengl.GlProgram;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.pathfinder.Target;
import java.util.HashMap;
import java.util.List;

import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.shader.BBSUniform;
import com.mojang.blaze3d.systems.RenderSystem;

import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.resources.Identifier;

import net.minecraft.client.model.Model;
/**
 * Custom shader/render foundation for BBS, migrated from the 1.21.1 GlProgram + JSON
 * shader-program system to the 1.21.5+ GPU pipeline.
 *
 * In 1.21.1 each effect was a {@code com.mojang.blaze3d.opengl.GlProgram} constructed from a
 * {@code <name>.json} program definition that referenced {@code <name>.vsh}/{@code <name>.fsh}.
 * In 1.21.5+ {@code GlProgram}, {@code RenderSystem.setShader(...)} and
 * {@code GameRenderer.getXxxProgram()} were removed; the JSON program format is gone. Rendering
 * now goes through a {@link RenderPipeline} (declaring vertex/fragment shader, vertex format,
 * blend, depth, cull, samplers, uniforms) wrapped in a {@link RenderType} via
 * {@link RenderType#of(String, RenderSetup)} / {@link RenderSetup#builder(RenderPipeline)}.
 *
 * The GLSL assets (assets/bbs/shaders/core/*.vsh|*.fsh) are kept as-is and referenced through the
 * shader Identifier {@code bbs:core/<name>} (no file extension; the loader appends it).
 *
 * TODO(1.21.11 render): the kept GLSL is still in the old 1.21.1 header/import style
 * (#version 150, loose `uniform` declarations, #moj_import &lt;light.glsl&gt;/&lt;fog.glsl&gt;).
 * 1.21.5 moved built-in uniforms into std140 UBO blocks (Projection / Fog / Lighting / DynamicTransforms)
 * and changed the import set. Each kept .vsh/.fsh almost certainly needs its header rewritten to the
 * new layout-block style before it will link. That is an asset migration, tracked separately.
 *
 * TODO(1.21.11 render): the per-draw custom uniforms each effect used to set imperatively via
 * {@code program.getUniform("...")} (ColorModulator, Target, HighlightColor, Size, Filters, Blur,
 * TextureSize, IViewRotMat, the two Light directions, NormalMat) no longer exist as mutable
 * GlUniforms. They must be supplied as UBO entries / DynamicUniforms and uploaded per render pass.
 * The custom uniform set for each pipeline is documented below so the caller-migration phase can
 * wire them up. Verify at runtime.
 */
public class BBSShaders
{
    /* All BBS shaders used "add / srcalpha / 1-srcalpha" in their JSON, i.e. standard alpha blending. */
    private static final BlendFunction BLEND = BlendFunction.TRANSLUCENT;

    /**
     * A model pipeline is registered per (variant, world) pair. The world axis exists for shaderpacks:
     * the world copy of a pipeline is assigned to one of the pack's programs
     * ({@link BBSRendering#assignIrisPipeline}), which is the only way its draws land in the pack's
     * G-buffers and survive the end-of-frame composite. Assignment is per pipeline and permanent, so
     * the shared copy — which also draws the form editor's and film panel's previews into BBS's own
     * framebuffers — must never be the assigned one: a run proved the pack's program follows it there
     * and clips the preview against the world's depth. {@link BBSRendering#isIrisWorldForms()} is the
     * switch between the two.
     */
    private record PipelineKey(ModelVariant variant, boolean world)
    {}

    /**
     * Registered model pipelines by variant; each is a separate GLSL compile (different PASS_MODE define).
     *
     * <p>MUST stay above the pipeline fields below: static fields initialise in declaration order, and
     * those fields call {@link #modelPipeline} — which reads this map. Declared after them it is still
     * null at that point, and the whole class fails to initialise.
     */
    private static final java.util.Map<PipelineKey, RenderPipeline> modelPipelines = new java.util.HashMap<>();

    /* ---- model ----
     * VertexFormat: POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL
     * Samplers: Sampler0 (albedo), Sampler1 (overlay), Sampler2 (lightmap)
     * Builtin std140 UBOs (1.21.5+): DynamicTransforms (ModelViewMat/ColorModulator),
     *                  Projection (ProjMat), Fog, Lighting (Light0/1_Direction).
     * The 1.21.1 per-instance NormalMat/IViewRotMat are gone: the pose normal matrix is now applied
     * CPU-side at buffer-build time (CubicCubeRenderer transforms each Normal before emitting it), so
     * the migrated bbs:core/model GLSL feeds the raw Normal straight into minecraft_mix_light.
     *
     * The field exists for its class-load side effect: it registers the variant every ordinary form
     * draw asks for, so it is compiled with the rest of the pipeline set rather than mid-frame.
     * Consumers reach it through {@link #getModelLayer}, which finds it memoized in modelPipelines.
     */
    @SuppressWarnings("unused")
    private static final RenderPipeline MODEL = modelPipeline(new ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, false), false);

    /* ---- model (culled) ----
     * The MODEL pipeline with backface culling ON, for geometry built as explicit front/back face
     * pairs — the billboard quad emits both faces with opposite winding AND opposite normals, and
     * relies on the GPU to drop the one turned away from the viewer. Without culling both survive:
     * they are coplanar, the back one is emitted second, and LEQUAL lets equal depth through, so
     * the quad ends up showing its back face and is lit from behind (mix_light 0.40 instead of the
     * front face's ~1.0). On 1.21.1 these draws went through the global GL state, where vanilla
     * keeps culling enabled — only LabelFormRenderer and cubic models with !isCulling() switched it
     * off around their own draws, and the billboard's deferred command was flagged cull = true.
     *
     * Registered eagerly for the same reason as MODEL; reached via {@link #getBoundCulledModelLayer()}.
     */
    @SuppressWarnings("unused")
    private static final RenderPipeline MODEL_CULLED = modelPipeline(new ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, true), false);

    /**
     * What distinguishes one model-pipeline variant from another. On 1.21.1 all three were mutable
     * state around a single program — {@code PassMode} a loose uniform, depth-write and cull global GL
     * toggles flipped per draw by {@link FormTranslucentQueue#flush()}. 1.21.5+ has none of that: a
     * pipeline is immutable, so each combination the form renderers actually ask for is its own
     * registered pipeline, built on demand from the same {@code bbs:core/model} GLSL with PASS_MODE
     * supplied as a shader define.
     *
     * @param pass       {@link FormTranslucentQueue#PASS_SINGLE}/{@code PASS_OPAQUE}/{@code PASS_TRANSLUCENT}
     * @param depthWrite solid geometry keeps writing depth so it self-occludes; flat single-quad forms don't
     * @param cull       the model's own culling flag (see MODEL_CULLED)
     */
    private static int DEBUG_TEXTURE_LAYERS;

    public record ModelVariant(int pass, boolean depthWrite, boolean cull)
    {
        public static final ModelVariant SINGLE = new ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, false);

        public ModelVariant withPass(int pass)
        {
            return new ModelVariant(pass, this.depthWrite, this.cull);
        }

        public ModelVariant withDepthWrite(boolean depthWrite)
        {
            return new ModelVariant(this.pass, depthWrite, this.cull);
        }

        /** The deferred command carries only the variant; the pipeline is resolved when the
         * queue is replayed, so a variant change cannot strand a stale RenderPipeline. */
        public static RenderPipeline pipelineFor(ModelVariant variant)
        {
            return mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline
                    .waehlenVerschraenkt(variant.cull(), variant.depthWrite());
        }

        public ModelVariant withCull(boolean cull)
        {
            return new ModelVariant(this.pass, this.depthWrite, cull);
        }

        private String suffix()
        {
            return (this.pass == FormTranslucentQueue.PASS_OPAQUE ? "_opaque"
                : this.pass == FormTranslucentQueue.PASS_TRANSLUCENT ? "_translucent"
                : this.pass == FormTranslucentQueue.PASS_TEX_OPAQUE ? "_tex_opaque"
                : this.pass == FormTranslucentQueue.PASS_TEX_TRANSLUCENT ? "_tex_translucent" : "")
                + (this.depthWrite ? "" : "_nodepth")
                + (this.cull ? "_culled" : "");
        }
    }


    /* ---- multilink ----
     * VertexFormat: POSITION_TEXTURE_COLOR
     * Samplers: Sampler0, Sampler3
     * Builtin std140 UBOs (1.21.5+): DynamicTransforms (ModelViewMat/ColorModulator), Projection (ProjMat).
     * Custom std140 UBO MultilinkInfo: Filters(vec4), Size(vec2) — the BBS-specific pixelate/erase params
     * the 1.21.1 shader set imperatively as loose `uniform`s. No fog/lighting (2D UI shader).
     */

    /* ---- subtitles ----
     * VertexFormat: POSITION_TEXTURE_COLOR
     * Samplers: Sampler0
     * Builtin std140 UBOs (1.21.5+): DynamicTransforms (ModelViewMat), Projection (ProjMat).
     * Custom std140 UBO SubtitlesInfo: Blur(vec2), TextureSize(vec2) — the BBS-specific blur params
     * the 1.21.1 shader set imperatively as loose `uniform`s. No ColorModulator/fog/lighting (2D UI shader).
     */
    private static final RenderPipeline SUBTITLES = registerSubtitles();

    /* ---- selection ----
     * VertexFormat: POSITION_TEXTURE_COLOR
     * Samplers: Sampler0 (the selection mask, R = selected)
     * Builtin std140 UBOs: DynamicTransforms (ModelViewMat), Projection (ProjMat).
     * Custom std140 UBO SelectionInfo: Phase(float), Scale(float) — marching-ants animation phase +
     * screen pixels per document texel, formerly loose uniforms. Dispatched via ScreenQuadPass.
     */
    private static final RenderPipeline SELECTION = registerSelection();

    /**
     * The std140 UBO block name shared by every migrated picker shader. The block packs the two
     * BBS-custom uniforms the old loose {@code uniform int Target} / {@code uniform vec4 HighlightColor}
     * became (vec4 first for std140 16-byte alignment):
     * <pre>layout(std140) uniform BBSPicker { vec4 HighlightColor; int Target; };</pre>
     * It is uploaded per draw by {@link mchorse.bbs_mod.client.render.picker.BBSPickerRenderer}; the
     * RenderType immediate path cannot carry it (it binds only the engine builtins), so picker draws
     * go through that renderer's manual render pass instead of {@link RenderType#draw}.
     */
    public static final String PICKER_UNIFORM = "BBSPicker";

    /* ---- picker_preview ----
     * VertexFormat: POSITION_TEX_COLOR
     * Samplers: Sampler0
     * Builtin std140 UBOs: DynamicTransforms (ModelViewMat/ColorModulator), Projection (ProjMat).
     * Custom std140 UBO: BBSPicker (HighlightColor vec4, Target int).
     */
    private static final RenderPipeline PICKER_PREVIEW = registerPicker(
        "picker_preview", DefaultVertexFormat.POSITION_TEX_COLOR, mchorse.bbs_mod.client.BBSPipelines.FILTER_BLOCK
    );

    /* ---- picker_models ----
     * VertexFormat: ENTITY
     * Samplers: Sampler0
     * Custom std140 UBO: BBSPicker (Target int); per-vertex sub-index added from UV2.x in the shader.
     */
    private static final RenderPipeline PICKER_MODELS = registerPicker(
        "picker_models", DefaultVertexFormat.ENTITY, mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline.MODELL_BLOCK
    );

    /* ---- particles ----
     * The NORMAL (non-picking) particle pipeline, the faithful equivalent of the 1.21.1
     * GameRenderer::getParticleProgram the original ParticleFormRenderer used for non-shaders
     * rendering (the picker_particles pipeline is for picking only — it outputs a Target-index
     * colour, not the texture). Migrated std140 clone of vanilla's particle shader.
     * VertexFormat: POSITION_TEXTURE_COLOR_LIGHT (matches ParticleEmitter's non-shaders buffer)
     * Samplers: Sampler0 (albedo), Sampler2 (lightmap)
     * Builtin std140 UBOs: DynamicTransforms (ModelViewMat/ColorModulator), Projection, Fog.
     */
    private static final RenderPipeline PARTICLES = registerParticles(false);

    /**
     * The same particle pipeline with blending off, for Bedrock's particles_opaque and
     * particles_alpha materials: only particles_blend blends the texture's alpha, the other two
     * merely cut out transparent pixels, which core/particles does on its own (discard at a < 0.1).
     * 1.21.1 picked this with RenderSystem.enable/disableBlend before the draw; blending is pipeline
     * state here, so the choice is a second pipeline instead.
     */
    private static final RenderPipeline PARTICLES_OPAQUE = registerParticles(false, false);

    /**
     * The world copy of the particle pipeline, assigned to the pack's PARTICLES program (see
     * {@link PipelineKey} for why the shared one cannot be). Built lazily on the first world draw
     * under a pack rather than in {@code <clinit>} — the shared fields above initialise in
     * declaration order and nothing here may run before the pipeline cache exists.
     */
    private static RenderPipeline particlesWorld;

    /* ---- billboard (no shading) ----
     * The unlit billboard pipeline: full texture brightness, no directional light, no lightmap —
     * the faithful equivalent of the 1.21.1 no-shading path, which drew through the vanilla
     * GameRenderer::getPositionTexColorProgram. Reuses vanilla's own position_tex_color GLSL, so
     * there is no BBS shader asset to maintain.
     * VertexFormat: POSITION_TEX_COLOR; Samplers: Sampler0 (albedo).
     * Builtin std140 UBOs: DynamicTransforms (ModelViewMat/ColorModulator), Projection.
     * TRIANGLES: BillboardFormRenderer builds two explicit triangles per side, and the item
     * capture path re-emits by the layer's draw mode — declaring TRIANGLES here keeps both the
     * immediate draw and the re-emit in the buffer's native mode. */
    private static final RenderPipeline BILLBOARD = registerBillboard();

    /* Pixel-art seam smoothing for BBS's own interface, see PixelArt. Each is vanilla's GUI pipeline
     * with only its FRAGMENT shader swapped, so blend, depth, vertex format and uniform blocks stay
     * exactly those of the draw it stands in for — the single difference is how the texture is
     * sampled. Component keeps vanilla's vertex shader too (its varyings are what our fragment reads). */
    /* Built on FIRST USE, not here: 26.3 aborts the whole shader reload on the first pipeline that
     * fails to compile, so an eager registration is a boot-time risk for a purely cosmetic effect.
     * Lazily, a failure degrades to vanilla sampling for that draw and nothing else. */
    private static RenderPipeline pixelArtPipeline;

    /* Lazily-built render layers (one per pipeline). RenderType.of caches nothing itself, so we
     * memoize here to keep a single instance the immediate buffer source can key on.
     *
     * Only the layers something actually draws through live here. The picker_preview / picker_models /
     * picker_billboard_no_shading effects are dispatched by BBSPickerRenderer's manual render pass
     * instead — a RenderType binds only the engine builtins and so can never carry the BBSPicker UBO
     * those shaders read (see PICKER_UNIFORM). */
    private static RenderType billboardLayer;
    private static RenderType pickerBillboardLayer;
    private static RenderType pickerParticlesLayer;
    private static RenderType particlesLayer;
    private static RenderType particlesOpaqueLayer;
    private static RenderType particlesWorldLayer;

    /**
     * Kept for API compatibility with the old {@code BBSShaders.setup()} callsite
     * (UIUtilityOverlayPanel). Pipelines are now registered once statically with the vanilla
     * pipeline registry and are reloaded by the engine on resource reload, so there is nothing to
     * re-create here. Left as a no-op.
     *
     * TODO(1.21.11 render): verify at runtime that no explicit re-registration is needed after a
     * resource-pack reload; if it is, move the register(...) calls here behind a guard.
     */

    /**
     * Register one pipeline set, absorbing a compile failure.
     *
     * <p>26.3 compiles every registered pipeline while the shader manager reloads, and a single
     * failing program aborts that reload - which leaves the client with no fonts, no atlases and a
     * black screen. While the shaders are being migrated, a broken program must therefore cost its
     * own feature only: log it once, keep the rest of the set alive, and let the client boot so the
     * failure is visible in the log instead of on an empty window.</p>
     */
    private static void safe(String name, Runnable registration)
    {
        try
        {
            registration.run();
        }
        catch (Throwable e)
        {
            org.slf4j.LoggerFactory.getLogger("BBS/pipelines").error(
                "[bbs:pipelines] " + name + " failed to build - that feature will draw nothing this session", e);
        }
    }
    public static void setup()
    {
        /* BUILD EVERY PIPELINE WE CAN PICK AT DRAW TIME, NOW - NOT ON FIRST USE.
         *
         * 26.3 compiles exactly the pipelines the vanilla registry knows about when the shader
         * manager reloads (ShaderManager -> PipelineCache), and RenderSystem.getCompiledPipeline
         * looks the result up by pipeline object. A pipeline built later - which is what our
         * memoised builders did - is never in that cache, so PreparedRenderType.draw dies with
         * "Failed to find or load pipeline bbs:pipeline/model" the moment a model is submitted.
         * That is exactly what the film editor hit.
         *
         * So this must run from the client initialiser (before the first shader reload), and it
         * has to touch every variant our renderers can ask for, not just the two static fields.
         * Keep the matrix below in sync with BBSShaders.ModelVariant usage: pass 0..4 (the
         * translucent queue's five passes) x cull on/off, depth write always on, plus the two
         * world copies the Iris path can select. */
        safe("getSelectionProgram", BBSShaders::getSelectionProgram);
        safe("getParticlesPipeline", BBSShaders::getParticlesPipeline);
        safe("getPickerBillboardProgram", BBSShaders::getPickerBillboardProgram);
        safe("getPickerBillboardNoShadingProgram", BBSShaders::getPickerBillboardNoShadingProgram);
        safe("getPickerModelsProgram", BBSShaders::getPickerModelsProgram);
        /* getPixelArtProgram() is deliberately NOT warmed up here - see its field comment. */
        getBillboardLayer(null);
        getParticlesLayer(false);
        getParticlesLayer(true);

        for (int pass = FormTranslucentQueue.PASS_SINGLE; pass <= FormTranslucentQueue.PASS_TEX_TRANSLUCENT; pass++)
        {
            modelPipeline(new ModelVariant(pass, true, false), false);
            modelPipeline(new ModelVariant(pass, true, true), false);
        }

        modelPipeline(new ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, false), true);
        modelPipeline(new ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, true), true);
    }

    /* ----------------------------------------------------------------------------------------
     * Public API — pipeline accessors. Names kept stable with the 1.21.1 GlProgram getters;
     * return type changed GlProgram -> RenderPipeline (the faithful 1.21.5 equivalent).
     * ---------------------------------------------------------------------------------------- */

    /** Die Pipeline fuer das Modell selbst -- die EINE Antwort (ref BBSShaders:51-67).
     *
     *  Es reicht NICHT, das nur in ModelVAOPipeline.waehlen zu tun: gezeichnet wird mit GENAU der
     *  Pipeline, die diese Methode liefert, und FormTranslucentQueue.needsSplit befragt dieselbe.
     *  Saehen die beiden verschiedene Objekte, entschiede die Warteschlange fuer den einen Shader
     *  und gezeichnet wuerde der andere. */
    public static RenderPipeline getModel()
    {
        if (com.afrobama.bbstools.client.solid.SolidVorschau.aktiv())
        {
            return com.afrobama.bbstools.client.solid.SolidVorschauPipeline.holen(false, true, true);
        }

        return ModelVAOPipeline.DURCHSICHTIG;
    }

    /** Umriss um das bearbeitete Replay -- liest die Kante aus demselben Stencil-Bild (ref :89-93). */
    public static RenderPipeline getReplayOutlineProgram()
    {
        return BBSPipelines.getReplayOutline();
    }

    public static RenderPipeline getMultilinkProgram()
    {
        return BBSPipelines.getMultilink();
    }

    public static RenderPipeline getSelectionProgram()
    {
        return SELECTION;
    }

    /**
     * The (non-world) particles pipeline itself — the vanilla-particle preview builds per-atlas
     * layers on it. Crucially it is {@code withCull(false)}: the preview's stand-in camera is
     * orbited freely, so a billboard's winding flips with the viewpoint, and the CULLED vanilla
     * particle pipelines drop every quad that happens to wind backwards — the particles were
     * perfectly present in the buffer and invisible on screen (probe-verified).
     */
    public static RenderPipeline getParticlesPipeline()
    {
        return PARTICLES;
    }

    public static RenderPipeline getPickerBillboardProgram()
    {
        return mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline.PICKER_BILLBOARD;
    }

    public static RenderPipeline getPickerBillboardNoShadingProgram()
    {
        return mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline.PICKER_BILLBOARD_OHNE_SCHATTIERUNG;
    }

    public static RenderPipeline getPickerModelsProgram()
    {
        return PICKER_MODELS;
    }

    /**
     * Drop the layer/pipeline caches after a resource (or shader) reload.
     *
     * <p>26.3 rebuilds the pipeline cache on reload, and a pipeline that fails to compile at that point
     * is absent from the new cache — but a {@link RenderType} created from it before the reload keeps
     * pointing at it, so the next draw throws "Failed to find or load pipeline …" inside the engine,
     * where nothing of ours can catch it. Recreating the layers after the reload makes them look the
     * pipeline up again. The pixel-art pipeline is also dropped so it re-validates instead of handing
     * back a handle from the previous cache.</p>
     */
    public static void invalidateAfterResourceReload()
    {
        pixelArtPipeline = null;

        texturedModelLayers.clear();

        billboardLayer = null;
        pickerBillboardLayer = null;
        pickerParticlesLayer = null;
        particlesLayer = null;
        particlesOpaqueLayer = null;
        particlesWorldLayer = null;
    }

    /** Textured UI quads (icons, BBS textures, in-panel previews) with the seam smoothing. */
    public static RenderPipeline getPixelArtProgram()
    {
        RenderPipeline pipeline = pixelArtPipeline;

        if (pipeline == null)
        {
            pipeline = pixelArtTexturePipeline("pixelart");

            /* Ask the cache once, right here, instead of discovering it at draw time: a pipeline that
             * fails to compile makes the draw disappear, and a missing pixel-art pipeline must degrade to
             * vanilla sampling - not to invisible icons. */
            try
            {
                com.mojang.blaze3d.systems.RenderSystem.getCompiledPipeline(pipeline);
            }
            catch (RuntimeException e)
            {
                org.slf4j.LoggerFactory.getLogger("BBS/pipelines").warn("BBS: the pixel-art pipeline did not compile; falling back to vanilla sampling", e);
                pipeline = null;
            }

            pixelArtPipeline = pipeline == null ? RenderPipelines.GUI_TEXTURED : pipeline;
            pipeline = pixelArtPipeline;
        }

        return pipeline;
    }

    /**
     * The smoothing counterpart of a vanilla GUI text pipeline, or null if that is not one.
     *
     * <p>Returns null on purpose: {@code bbs:core/pixelart_text} declares the WORLD-text varyings
     * (spherical/cylindrical distances at locations 0/1, vertexColor at 2, texCoord0 at 3), while a GUI
     * text draw carries vertexColor at 0 and texCoord0 at 1. Swapping that fragment shader into a GUI text
     * pipeline links two interfaces that do not match - which is why this used to be a stub. Restoring text
     * smoothing needs a GUI-shaped variant of the shader, not a different snippet.</p>
     */
    public static RenderPipeline getPixelArtTextProgram(RenderPipeline vanilla)
    {
        return null;
    }

    /* ----------------------------------------------------------------------------------------
     * Public API — render-layer accessors. These wrap the pipeline in a RenderType ready for a
     * MultiBufferSource. Use these from form/UI renderers instead of the old
     * RenderSystem.setShader(...) + manual buffer flow.
     * ---------------------------------------------------------------------------------------- */

    /**
     * Model layers keyed by variant + the texture they sample. Keyed by texture because a layer with no
     * texture leaves Sampler0 to whatever the driver had — which is how models drew blurred even though
     * their textures were NEAREST and GL agreed. (The form editor never showed it: its preview draws
     * through a vanilla entity layer keyed on the adopted texture, which carries that texture's own
     * sampler.) Keyed by variant because pass/depth-write/cull are pipeline state on 1.21.5+.
     */
    private record ModelLayerKey(ModelVariant variant, net.minecraft.resources.Identifier texture, boolean world)
    {}

    private static final java.util.Map<ModelLayerKey, RenderType> texturedModelLayers = new java.util.HashMap<>();

    /**
     * The model layer for {@code variant}, bound to {@code texture} (null = no texture bound). Inside
     * the world-forms span with a shaderpack on it resolves to the world copy of the pipeline — the
     * one assigned to the pack's entity program (see {@link PipelineKey}); everywhere else, and always
     * without a pack, the shared copy with BBS's own shader.
     */
    public static RenderType getModelLayer(ModelVariant variant, net.minecraft.resources.Identifier texture)
    {
        /* Vanilla entity layers instead of a pipeline of our own.
         *
         * The custom pipeline was registered by hand and never reached the engine's prepared-frame path, so the
         * dynamic transforms it needs were never uploaded: the first world form drew with a null buffer view and
         * took the whole frame with it. The engine's own entity layers are prepared in full (transform, light,
         * overlay, atlas) whenever they are submitted, so the geometry only has to be correct here.
         *
         * A null texture means "the renderer bound nothing", which for block forms is the block atlas. Feeding
         * LOCATION_BLOCKS there is what turns the white untextured box back into the block's own texture. */
        net.minecraft.resources.Identifier resolved = texture == null
            ? net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS
            : texture;

        return texturedModelLayers.computeIfAbsent(new ModelLayerKey(variant, resolved, false), (key) ->
        {
            if (DEBUG_TEXTURE_LAYERS < 40)
            {
                DEBUG_TEXTURE_LAYERS++;
                System.out.println("[BBS-TEX] model layer cull=" + key.variant().cull()
                    + " texture=" + key.texture() + (texture == null ? " (block atlas fallback)" : ""));
            }

            return key.variant().cull()
                ? net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutCull(key.texture())
                : net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(key.texture());
        });
    }

    /**
     * The model layer for {@code variant}, bound to whatever texture the renderers last bound through BBS's
     * own texture manager — which is how the immediate model path has always chosen its texture. Resolving
     * it into a real TextureSetup is what keeps Sampler0 on that texture's own sampler.
     */
    public static RenderType getBoundModelLayer(ModelVariant variant)
    {
        mchorse.bbs_mod.graphics.texture.Texture bound = mchorse.bbs_mod.BBSModClient.getTextures().getLastBound();

        return getModelLayer(variant, bound == null ? null : mchorse.bbs_mod.graphics.texture.AdoptedTexture.identifier(bound));
    }

    public static RenderType getModelLayer(net.minecraft.resources.Identifier texture)
    {
        return getModelLayer(ModelVariant.SINGLE, texture);
    }

    public static RenderType getBoundModelLayer()
    {
        return getBoundModelLayer(ModelVariant.SINGLE);
    }

    /**
     * The backface-culled single-pass model layer: for geometry that emits front AND back faces itself and
     * expects the GPU to keep only the one facing the viewer (see MODEL_CULLED).
     */
    public static RenderType getBoundCulledModelLayer()
    {
        return getBoundModelLayer(ModelVariant.SINGLE.withCull(true));
    }

    /** Unlit billboard layers keyed by texture, mirroring {@link #getModelLayer(net.minecraft.resources.Identifier)}. */
    private static final java.util.Map<net.minecraft.resources.Identifier, RenderType> texturedBillboardLayers = new java.util.HashMap<>();

    /**
     * The unlit (no-shading) billboard layer bound to the last texture the BBS texture manager bound —
     * same resolution rule as {@link #getBoundModelLayer()}. Full texture brightness: vanilla
     * position_tex_color applies neither directional light nor the lightmap, which is exactly how the
     * 1.21.1 no-shading billboard drew.
     */
    public static RenderType getBoundBillboardLayer()
    {
        mchorse.bbs_mod.graphics.texture.Texture bound = mchorse.bbs_mod.BBSModClient.getTextures().getLastBound();

        return getBillboardLayer(bound == null ? null : mchorse.bbs_mod.graphics.texture.AdoptedTexture.identifier(bound));
    }

    /**
     * The unlit billboard layer for a texture named outright, for a draw whose texture never goes through
     * the BBS texture manager's bind — the framebuffer form's picture, which lives in a device texture and
     * reaches the layers only by its adopted id.
     */
    public static RenderType getBillboardLayer(net.minecraft.resources.Identifier id)
    {
        if (id == null)
        {
            if (billboardLayer == null)
            {
                billboardLayer = RenderType.create(BBSMod.MOD_ID + "_billboard", RenderSetup.builder(BILLBOARD)
                    .createRenderSetup());
            }

            return billboardLayer;
        }

        return texturedBillboardLayers.computeIfAbsent(id, (key) -> RenderType.create(
            BBSMod.MOD_ID + "_billboard_" + key.getPath(),
            RenderSetup.builder(BILLBOARD)
                .withTexture("Sampler0", key)
                .createRenderSetup()));
    }

    /** The untextured single-pass model layer (Sampler0 left to the driver — see {@link #getModelLayer(ModelVariant, net.minecraft.resources.Identifier)}). */
    public static RenderType getModelLayer()
    {
        return getModelLayer(ModelVariant.SINGLE, null);
    }

    public static RenderType getPickerBillboardLayer()
    {
        if (pickerBillboardLayer == null)
        {
            pickerBillboardLayer = layer("picker_billboard", mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline.PICKER_BILLBOARD, true);
        }

        return pickerBillboardLayer;
    }

    public static RenderType getPickerParticlesLayer()
    {
        if (pickerParticlesLayer == null)
        {
            pickerParticlesLayer = layer("picker_particles", mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline.PICKER_PARTIKEL, false);
        }

        return pickerParticlesLayer;
    }

    /**
     * The normal (non-picking) particle layer. Built with only useLightmap() (Sampler2) — the
     * POSITION_TEXTURE_COLOR_LIGHT format has no overlay (UV1), so unlike {@link #layer} it must NOT
     * call useOverlay(). Sampler0 (the per-emitter texture) is fed via the global texture binding
     * ParticleEmitter.render performs before the draw, same as BillboardFormRenderer.
     */
    /** One particle layer per (texture, blend). A shared layer can carry only one texture, and every
     *  emitter owns its own -- so keying by texture is not an optimisation, it is the only shape that
     *  can be correct. Not evicted: emitters and their textures come from packs, a few hundred at
     *  most, and a RenderType is a handful of references. The cap below is a guard against a caller
     *  that mints identifiers per frame, not against normal use. */
    private static final java.util.Map<String, RenderType> partikelSchichten = new java.util.HashMap<>();

    private static final int PARTIKEL_SCHICHTEN_MAX = 512;

    /** True for the shared particle layers this class owns -- i.e. NOT a picker layer. The picking
     *  pass builds its own layers (render index in the colour output), and re-keying those onto an
     *  emitter texture would break picking. */
    public static boolean istPartikelSchicht(RenderType layer)
    {
        if (layer == null)
        {
            return false;
        }

        if (layer == particlesLayer || layer == particlesOpaqueLayer || layer == particlesWorldLayer)
        {
            return true;
        }

        for (RenderType bekannt : partikelSchichten.values())
        {
            if (bekannt == layer)
            {
                return true;
            }
        }

        return false;
    }

    public static RenderType getParticlesLayer(net.minecraft.resources.Identifier textur, boolean blend)
    {
        String schluessel = (blend ? "b|" : "o|") + textur;

        RenderType fertig = partikelSchichten.get(schluessel);

        if (fertig != null)
        {
            return fertig;
        }

        if (partikelSchichten.size() >= PARTIKEL_SCHICHTEN_MAX)
        {
            partikelSchichten.clear();
        }

        RenderType neu = RenderType.create(
            BBSMod.MOD_ID + "_particles_" + (blend ? "blend" : "opaque") + "_" + textur,
            RenderSetup.builder(blend ? PARTICLES : PARTICLES_OPAQUE)
                .useLightmap()
                .withTexture("Sampler0", textur)
                .createRenderSetup());

        partikelSchichten.put(schluessel, neu);

        return neu;
    }

    public static RenderType getParticlesLayer()
    {
        if (BBSRendering.isIrisWorldForms())
        {
            if (particlesWorldLayer == null)
            {
                if (particlesWorld == null)
                {
                    particlesWorld = registerParticles(true);
                }

                particlesWorldLayer = RenderType.create(BBSMod.MOD_ID + "_particles_world", RenderSetup.builder(particlesWorld)
                    .useLightmap()
                    .createRenderSetup());
            }

            return particlesWorldLayer;
        }

        if (particlesLayer == null)
        {
            RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(PARTICLES)
                .useLightmap();

            particlesLayer = RenderType.create(BBSMod.MOD_ID + "_particles", setup.createRenderSetup());
        }

        return particlesLayer;
    }

    /**
     * The normal particle layer for a given scheme material: blending only for
     * {@link mchorse.bbs_mod.particles.ParticleMaterial#BLEND}, as on 1.21.1.
     *
     * Under a shader pack the world copy is returned either way - its pipeline is the one handed to
     * Iris as the pack's PARTICLES program, and a second world pipeline would have nothing to be
     * assigned to. Picking never reaches here: the picker pipelines have blending off already.
     */
    public static RenderType getParticlesLayer(boolean blend)
    {
        if (blend || BBSRendering.isIrisWorldForms())
        {
            return getParticlesLayer();
        }

        if (particlesOpaqueLayer == null)
        {
            RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(PARTICLES_OPAQUE)
                .useLightmap();

            particlesOpaqueLayer = RenderType.create(BBSMod.MOD_ID + "_particles_opaque", setup.createRenderSetup());
        }

        return particlesOpaqueLayer;
    }

    /* ----------------------------------------------------------------------------------------
     * Builders
     * ---------------------------------------------------------------------------------------- */

    /**
     * Build and register the model pipeline. It declares
     * the four builtin std140 UBO blocks the migrated {@code bbs:core/model} GLSL imports
     * (light.glsl / fog.glsl / dynamictransforms.glsl / projection.glsl). Declared in the same order
     * the vanilla entity pipeline uses (DynamicTransforms, Projection, Fog, Lighting) so the engine
     * binds them; without these the model shader fails to link and every world draw is a no-op.
     *
     * <p>One pipeline per {@link ModelVariant}: PASS_MODE rides in as a shader define (the 1.21.1 loose
     * uniform is gone), and depth-write/cull are pipeline state now instead of GL toggles flipped around
     * the draw. Registered on first request and memoized — the engine compiles the GLSL lazily, so a
     * variant nothing asks for costs nothing.
     */
    private static RenderPipeline modelPipeline(ModelVariant variant, boolean world)
    {
        PipelineKey key = new PipelineKey(variant, world);
        RenderPipeline existing = modelPipelines.get(key);

        if (existing != null)
        {
            return existing;
        }

        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/model");

        /* Seeded from the vanilla ENTITY snippet, not hand-built. The shader below imports
         * minecraft:light/dynamictransforms/projection/fog and reads Sampler0/Sampler1/Sampler2, i.e. it is
         * an entity-level program; the snippet supplies the vertex format, topology, Sampler0/Sampler2 and
         * the matrices/fog/lighting bind groups that contract requires. Everything it does not cover
         * (location, shaders, cull, pass define, the overlay sampler) is still ours. */
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelinesAccess.ENTITY_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/model" + variant.suffix() + (world ? "_world" : "")))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withCull(variant.cull())
            /* 26.3: a snippet only carries the geometry + bind-group contract - colour targets are
             * declared per pipeline. Vanilla's ENTITY_CUTOUT appends ColorTargetState.DEFAULT and
             * ENTITY_TRANSLUCENT appends new ColorTargetState(BlendFunction.TRANSLUCENT), precisely
             * because ENTITY_SNIPPET declares none. Seeding from the snippet and building straight away
             * therefore produced a zero-target pipeline, and the engine threw "Render pass color
             * attachment count must match pipeline color target state count" the first time this layer
             * was drawn in a single-attachment pass (the first-person hand pass, i.e. simply holding a
             * BBS item). Blending follows the pass: the translucent passes need it, the rest do not. */
            .withColorTargetState(variant.pass() == FormTranslucentQueue.PASS_TRANSLUCENT
                || variant.pass() == FormTranslucentQueue.PASS_TEX_TRANSLUCENT
                ? new ColorTargetState(BLEND) : ColorTargetState.DEFAULT);
        /* ENTITY_SNIPPET does NOT contain Sampler1 — 26.3 adds the overlay sampler per pipeline that
         * samples it (RenderPipelines builds ENTITY_SOLID as builder(ENTITY_SNIPPET) +
         * BindGroupLayouts.SAMPLER1, and the entity pipelines that never read the overlay pass a
         * NO_OVERLAY define instead). model.vsh samples Sampler1 for the overlay colour and every model
         * RenderType here calls RenderSetup#useOverlay, so the binding belongs in this pipeline's
         * contract: PipelineBuilder#generateBackendCreateInfo resolves each SPIR-V descriptor name
         * against the flattened bind-group layouts and fails the compile with "Unable to find shader
         * defined uniform (Sampler1)" when the layout has no such uniform. Without this line the
         * pipeline comes back null and the whole model/lit/textured family silently stops drawing. */
        builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
        /* model.vsh:17 / model.fsh:8 declare `layout(std140) uniform ModelInfo { … }` (NormalMat0..2,
         * LichtOverlay, Modus, Material) — the block ModelVAOPipeline.GRUPPE_MODELL carries for the
         * ModelVAO lane. ENTITY_SNIPPET cannot supply it: it is vanilla's entity contract, so the first
         * compile of model_tex_opaque died with "Unable to find shader defined uniform (ModelInfo)" and
         * 26.3 aborts the entire shader reload on the first failed pipeline. Only the block goes in here;
         * Sampler0/Sampler1/Sampler2 already arrive through the snippet and SAMPLER1 above, and naming a
         * sampler twice would be the next compile failure. */
        builder.withBindGroupLayout(BindGroupLayout.builder()
            .withUniform(ModelVAOPipeline.MODELL_BLOCK, UniformType.UNIFORM_BUFFER)
            .build());
        /* 26.3: RenderPipeline.Builder 不再有 withSampler（**旧 per-pipeline sampler 已不存在**）——
         * 采样器改由 RenderType/RenderSetup 的 withTexture("SamplerN", ...) 声明，别再按旧写法加回来。 */

        if (variant.pass() != FormTranslucentQueue.PASS_SINGLE)
        {
            builder.withShaderDefine("PASS_MODE", variant.pass());
        }

        RenderPipeline pipeline = RenderPipelinesAccess.register(builder.build());

        if (world)
        {
            /* The model pipeline IS a vanilla entity pipeline with BBS's shader in it — same vertex
             * format, same blend, same depth rules — so a shaderpack should treat it as one, and the
             * honest way to say that is to point at the vanilla pipeline it clones rather than to name a
             * program family. Naming one is what gave forms the ENTITIES_ALPHA program, whose alpha test
             * reads vertex alpha as a discard threshold and deleted every fully opaque form under a pack.
             * Mirroring also brings the shadow-pass assignment (forms cast shadows again) and Iris's own
             * per-phase choice (the hand renderer gets a hand program). See BBSRendering#mirrorIrisPipeline. */
            BBSRendering.mirrorIrisPipeline(pipeline, modelPrototype(variant));
        }

        modelPipelines.put(key, pipeline);

        return pipeline;
    }

    /**
     * The vanilla pipeline a model variant is the BBS-shaded twin of — what a shaderpack should mirror
     * (see {@link BBSRendering#mirrorIrisPipeline}).
     *
     * <p>Cutout, not solid, is the right twin for the ordinary passes: BBS models sample textures with
     * see-through texels and rely on them being dropped, which is exactly what vanilla's cutout entity
     * pipelines mean. Cull follows the variant, since vanilla keeps a culled and an unculled cutout
     * pipeline for the same reason BBS does.
     */
    private static RenderPipeline modelPrototype(ModelVariant variant)
    {
        if (variant.pass() == FormTranslucentQueue.PASS_TRANSLUCENT)
        {
            return RenderPipelines.ENTITY_TRANSLUCENT;
        }

        return variant.cull() ? RenderPipelines.ENTITY_CUTOUT : RenderPipelines.ENTITY_CUTOUT;
    }

    /**
     * Build and register the unlit billboard pipeline on vanilla's own {@code position_tex_color}
     * shader (see the BILLBOARD field note). Cull ON, like the 1.21.1 draw: the billboard emits the
     * quad as an explicit front/back face pair with opposite winding, so culling keeps exactly one
     * of them — the one facing the viewer. Negative form scales flip both windings together, which
     * only swaps which of the two survives, never drops both. Without culling the two coplanar
     * faces stack, and a semi-transparent texture is blended over itself.
     */
    private static RenderPipeline registerBillboard()
    {
        Identifier shader = Identifier.fromNamespaceAndPath("minecraft", "core/position_tex_color");

        /* TODO(26.3 verify): the builder chain below was lost in an earlier bulk edit that left only
         * "builder = null; ... return pipeline;" behind. Rebuilt from the javadoc above (cull ON,
         * unlit) and from the shape of modelPipeline(): same std140 blocks minus Lighting, blend on
         * because billboards are drawn with alpha. If the in-game billboard comes out too bright or
         * wrongly depth-tested, this is the place to look. */
        RenderPipeline.Builder builder = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/billboard"))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BLEND))
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
            .withCull(true)
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).build())
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("Projection", UniformType.UNIFORM_BUFFER).build())
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("Fog", UniformType.UNIFORM_BUFFER).build())
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0);

        return RenderPipelinesAccess.register(builder.build());
    }

    /**
     * Build and register the particles pipeline. Like {@link #modelPipeline} it declares the builtin
     * std140 UBOs the migrated {@code bbs:core/particles} GLSL imports (fog / dynamictransforms /
     * projection), but no Lighting block (particles are not directionally lit) and the
     * PARTICLE format the emitter builds. Sampler0 = albedo, Sampler2 = lightmap.
     */
    private static RenderPipeline registerParticles(boolean world)
    {
        return registerParticles(world, true);
    }

    private static RenderPipeline registerParticles(boolean world, boolean blend)
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/particles");

        /* Seeded from ENTITY_NO_LIGHTMAP_SNIPPET: bbs:core/particles imports dynamictransforms/
         * projection/fog and reads Sampler0 (albedo) + Sampler2 (lightmap), which is precisely that
         * vanilla contract. The hand-built group list had no sampler groups and collided on binding
         * indices, so the pipeline could not compile and every particle draw was dropped. */
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelinesAccess.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/particles" + (world ? "_world" : "") + (blend ? "" : "_opaque")))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withCull(false);

        if (blend)
        {
            builder.withColorTargetState(new ColorTargetState(BLEND));
        }
        else
        {
            /* 26.3: a pipeline with zero colour targets is only legal inside a depth-only pass. This
             * layer writes pixels into the colour attachment and merely does not blend, so it has to
             * declare one target: ColorTargetState.DEFAULT = (no blend, RGBA8_UNORM, WRITE_ALL).
             * Declaring it as withUnusedColorTargetState(0) made the engine throw
             * "Render pass color attachment count must match pipeline color target state count"
             * the moment any single-attachment pass (e.g. the hand pass) drew this layer. */
            builder.withColorTargetState(ColorTargetState.DEFAULT);
        }

        RenderPipeline pipeline = RenderPipelinesAccess.register(builder.build());

        if (world)
        {
            BBSRendering.assignIrisPipeline(pipeline, BBSRendering.IrisProgramKind.PARTICLE);
        }

        return pipeline;
    }

    /**
     * Build and register the multilink pipeline (texture-picker pixelate/erase preview). Declares the
     * builtin std140 UBOs the migrated {@code bbs:core/multilink} GLSL imports (DynamicTransforms for
     * ModelViewMat + ColorModulator, Projection for ProjMat) plus the custom std140 {@code MultilinkInfo}
     * block carrying the BBS-specific Filters(vec4)/Size(vec2) that the 1.21.1 shader set as loose
     * uniforms. No Fog/Lighting — it is a 2D UI shader.
     *
     * TODO(1.21.11 render): the per-draw MultilinkInfo UBO (Filters/Size) still needs to be uploaded by
     * the caller when this pipeline is actually dispatched — the multilink editor currently routes
     * through the deprecated Batcher2D.texturedBox bridge which ignores the pipeline, so the values are
     * not yet supplied. Wire the UBO when the multilink preview is re-routed onto this layer.
     */
    private static RenderPipeline registerMultilink()
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/multilink");

        RenderPipeline.Builder builder = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/multilink"))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BLEND))
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
            .withCull(false)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            /* multlink.fsh also samples Sampler3 (the second texture); vanilla has no bind-group
             * constant carrying binding 3, and this pipeline is not dispatched yet (the editor routes
             * its preview through ScreenQuadPass + setUniform), so only Sampler0 is declared here. */
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("MultilinkInfo", UniformType.UNIFORM_BUFFER).build());

        return RenderPipelinesAccess.register(builder.build());
    }

    /**
     * Build and register the subtitles pipeline (blurred subtitle text). Declares the builtin std140
     * UBOs the migrated {@code bbs:core/subtitles} GLSL imports (DynamicTransforms for ModelViewMat,
     * Projection for ProjMat) plus the custom std140 {@code SubtitlesInfo} block carrying the
     * BBS-specific Blur(vec2)/TextureSize(vec2) that the 1.21.1 shader set as loose uniforms. No
     * ColorModulator/Fog/Lighting — it is a 2D UI shader that modulates by vertexColor only.
     *
     * TODO(1.21.11 render): the per-draw SubtitlesInfo UBO (Blur/TextureSize) still needs to be uploaded
     * by the caller when this pipeline is actually dispatched — the subtitle renderer currently routes
     * through the deprecated Batcher2D.texturedBox bridge which ignores the pipeline, so the values are
     * not yet supplied. Wire the UBO when the subtitle blur is re-routed onto this layer.
     */
    /**
     * Build and register the selection (marching ants) pipeline. Blend off — the shader either
     * discards or writes an opaque checker texel; no depth (a flat overlay into its own target).
     */
    private static RenderPipeline registerSelection()
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/selection");

        RenderPipeline.Builder builder = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/selection"))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
            /* Blend off: the fragment shader discards or writes an opaque checker texel (see the javadoc). */
            /* Same reasoning as registerParticles(false): "no blend but still write colour" is one
             * colour target with the write mask full, not zero targets. */
            .withColorTargetState(ColorTargetState.DEFAULT)
            /* No depth: this is a flat overlay into its own target. ALWAYS_PASS + writeDepth=false is the
             * 26.3 spelling of "disabled" (there is no NO_DEPTH_TEST constant): the test never rejects
             * the quad and the pass never writes depth, so it neither occludes nor gets occluded. */
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            /* Sampler0: selection.fsh samples the checker texture. */
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            /* SelectionInfo (Phase, Scale) is the BBS-specific block the fragment shader imports. */
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("SelectionInfo", UniformType.UNIFORM_BUFFER).build());

        return RenderPipelinesAccess.register(builder.build());
    }

    /**
     * Vanilla's {@code prototype} with its fragment shader replaced by {@code bbs:core/<name>}.
     *
     * <p>Copied rather than rebuilt from scratch on purpose: these pipelines stand in for a vanilla
     * draw mid-frame, so every other piece of state — blend function, depth test, write masks, vertex
     * format, declared samplers and uniform blocks — has to be the one vanilla would have used. Naming
     * them by hand means re-deriving that list from vanilla's private snippets and re-deriving it again
     * every time they change; asking the prototype cannot drift.</p>
     */
    private static RenderPipeline pixelArtTexturePipeline(String name)
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/" + name);

        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelinesAccess.GUI_TEXTURED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/" + name))
            .withFragmentShader(shader)
            /* Same contract as above: GUI_TEXTURED_SNIPPET carries no colour target of its own, so the
             * pipeline has to declare one or the first draw into a colour pass throws. Pixel-art
             * textures are drawn as blended GUI quads, hence TRANSLUCENT rather than DEFAULT. */
            .withColorTargetState(new ColorTargetState(BLEND))
            .build();

        return RenderPipelinesAccess.register(pipeline);
    }
    /**
     * Subtitles are a blended, unlit overlay drawn into the world pass: {@code bbs:core/subtitles} imports
     * dynamictransforms/projection in the vertex stage and samples Sampler0 in the fragment stage, so the
     * pipeline is the same shape as the billboard one with blending on and depth testing off.
     *
     * <p>This used to be a stub returning {@code null}, which meant every subtitle draw dereferenced a null
     * pipeline the moment anyone enabled them.</p>
     */
    private static RenderPipeline registerSubtitles()
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/subtitles");

        RenderPipeline pipeline = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/subtitles"))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BLEND))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            /* The fragment shader declares the custom std140 block SubtitlesInfo; a shader that
             * reads a uniform block the pipeline never declares fails to compile, and 26.3 aborts the
             * whole shader reload on the first failed pipeline - which is exactly how a missing line
             * here turns into a black screen at boot. */
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("SubtitlesInfo", UniformType.UNIFORM_BUFFER).build())
            /* Sampler BEFORE the custom block, matching registerSelection: the vertex stage pulls
             * DynamicTransforms/Projection first, then the fragment stage's own group. */
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .build();

        return RenderPipelinesAccess.register(pipeline);
    }

    /**
     * Build and register a picker RenderPipeline. The migrated {@code bbs:core/picker_*} GLSL imports
     * the builtin DynamicTransforms (ModelViewMat/ColorModulator) and Projection (ProjMat) std140 UBOs
     * and declares one custom std140 block, {@link #PICKER_UNIFORM} (HighlightColor vec4, Target int),
     * uploaded per draw. Only Sampler0 is used (picking never samples the lightmap). The original
     * 1.21.1 picker programs declared a Sampler2 they never read; it is dropped here.
     */
    private static RenderPipeline registerPicker(String name, VertexFormat format, String block)
    {
        Identifier shader = Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "core/" + name);

        RenderPipeline.Builder builder = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(BBSMod.MOD_ID, "pipeline/" + name))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, format).withPrimitiveTopology(PrimitiveTopology.QUADS)
            /* Blend MUST be off for every picker pipeline. The geometry pickers encode an object index in
             * the exact vertex colour, and a blended pixel is a corrupt id. picker_preview writes the
             * highlight colour into an off-screen target that is later composited by the caller's blit:
             * blending it against the transparent-black clear premultiplied it, so the blit multiplied by
             * alpha a SECOND time and any highlight below full opacity came out dark (it looked right only
             * at alpha 1, where the square is a no-op). */
            /* One colour target with blending off: the picker writes an exact object id into the
             * colour attachment, so it must not blend, but it must still write (a zero-target
             * pipeline is only legal in a depth-only pass and throws when a colour pass binds it). */
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
            .withCull(false)
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).build())
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("Projection", UniformType.UNIFORM_BUFFER).build())
            /* PICKER_UNIFORM (BBSPicker: HighlightColor vec4, Target int) is a bind-group uniform -
             * RenderPipeline.Builder has no withUniform(String, UniformType) of its own. */
            .withBindGroupLayout(BindGroupLayout.builder().withUniform(PICKER_UNIFORM, UniformType.UNIFORM_BUFFER).build())
            /* Der Block, den der Shader selbst deklariert: picker_preview liest FilterInfo (Bildfilter-
             * Vertrag), die vier Form-Picker lesen ModelInfo (Modus.x = Durchgangsart, Modus.y =
             * Kennung - frueher das Uniform "Target"). Ohne diesen Eintrag scheitert schon das
             * Erzeugen der Pipeline mit "Unable to find shader defined uniform (...)" und das
             * Auswahlbild bleibt leer. */
            .withBindGroupLayout(BindGroupLayout.builder().withUniform(block, UniformType.UNIFORM_BUFFER).build())
            /* Sampler0: every picker fragment shader samples the form texture, so the sampler binding has to be
             * part of the pipeline contract - a shader that reads a sampler the pipeline never declares is a
             * compile error, and the pipeline then comes back null from the cache. */
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0);

        return RenderPipelinesAccess.register(builder.build());
    }

    /**
     * Wrap a pipeline in a RenderType. The expected buffer size mirrors the vanilla entity-layer
     * default; affectsOutline/translucent are passed through to RenderSetup.
     */
    private static RenderType layer(String name, RenderPipeline pipeline, boolean useLightmapOverlay)
    {
        RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline);

        if (useLightmapOverlay)
        {
            setup.useLightmap().useOverlay();
        }

        return RenderType.create(BBSMod.MOD_ID + "_" + name, setup.createRenderSetup());
    }

    /* ------------------------------------------------------------------ *
     * BBS2 shader descriptors
     *
     * These descriptors are what the 26.3 submission paths (FormTranslucentQueue,
     * ModelVAORenderer) build their RenderPipeline from: name/format/samplers/
     * uniforms are copied from BBS2, the pipeline object comes from the engine.
     * BBSRenderContext and its replay cluster are gone (see docs/BBS2-PORT-NOTES.md).
     * ------------------------------------------------------------------ */

    private static final float[] IDENTITY_MAT4 = {
        1F, 0F, 0F, 0F,
        0F, 1F, 0F, 0F,
        0F, 0F, 1F, 0F,
        0F, 0F, 0F, 1F
    };

    private static final BBSShader COLOR = new BBSShader("color", DefaultVertexFormat.POSITION_COLOR, List.of(), new BBSUniform[] {
        BBSUniform.matrix("ModelViewMat", IDENTITY_MAT4),
        BBSUniform.matrix("ProjMat", IDENTITY_MAT4),
        BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F)
    });

    /** Same shape as {@link #COLOR}, but sampling a texture with the RGB channels de-multiplied. */
    private static final BBSShader UNPREMULTIPLY = new BBSShader("texture_unpremultiply", "texture", DefaultVertexFormat.POSITION_TEX_COLOR, List.of("Sampler0"), List.of("BBS_UNPREMULTIPLY"), new BBSUniform[] {
        BBSUniform.matrix("ModelViewMat", IDENTITY_MAT4),
        BBSUniform.matrix("ProjMat", IDENTITY_MAT4),
        BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F)
    });

    public static BBSShader getColor()
    {
        return COLOR;
    }

    /**
     * Model-capture vertex layout: exactly the attribute list {@code bbs:core/texture.vsh} declares
     * (Position, Color, UV0). It is built here instead of reusing an engine format so the shader
     * locations and the vertex binding come from one list and cannot drift apart.
     */
    public static final VertexFormat MODEL_TEXTURE_FORMAT = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT)
        .addAttribute("Color", GpuFormat.RGBA8_UNORM)
        .addAttribute("UV0", GpuFormat.RG32_FLOAT)
        .build();

    /**
     * Textured model capture: the {@code texture} program with Sampler0. Deliberately without the
     * BBS_UNPREMULTIPLY define — model atlases are straight-alpha, so the RGB divide that
     * {@link #UNPREMULTIPLY} performs for framebuffer composites would brighten every alpha edge.
     */
    private static final BBSShader MODEL_TEXTURE = new BBSShader("texture_model", "texture", MODEL_TEXTURE_FORMAT, List.of("Sampler0"), List.of(), new BBSUniform[] {
        BBSUniform.matrix("ModelViewMat", IDENTITY_MAT4),
        BBSUniform.matrix("ProjMat", IDENTITY_MAT4),
        BBSUniform.floats("ColorModulator", 1F, 1F, 1F, 1F)
    });

}
