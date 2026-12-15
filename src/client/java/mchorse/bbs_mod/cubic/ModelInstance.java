package mchorse.bbs_mod.cubic;
import java.util.HashMap;

import mchorse.bbs_mod.utils.GuiSubmitStub;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.pathfinder.Target;

import mchorse.bbs_mod.bobj.BOBJBone;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.render.picker.BBSPickerRenderer;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.jem.CemAnimation;
import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.cubic.model.ArmorType;
import mchorse.bbs_mod.cubic.model.View;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.cubic.render.CubicCubeRenderer;
import mchorse.bbs_mod.cubic.render.CubicMatrixRenderer;
import mchorse.bbs_mod.cubic.render.CubicRenderer;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.cubic.render.vao.ModelDrawBatch;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.render.vao.ModelVAOPipeline;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.cubic.weld.ModelWeld;
import mchorse.bbs_mod.cubic.weld.WeldBinding;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.utils.FormMaterialLevels;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;

import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;

import mchorse.bbs_mod.client.renderer.Tesselator;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import mchorse.bbs_mod.client.render.MeshReplay;
import net.minecraft.client.renderer.rendertype.RenderType;

public class ModelInstance implements IModelInstance
{
    public final String id;
    public IModel model;
    public Animations animations;

    /** Live procedural OptiFine CEM animation, when this model was loaded from a .jem; null otherwise. */
    public CemAnimation cemAnimation;

    /* The channels token: which (form, entity, transition, frame, pose version) the asset's
     * pose currently holds. The instance is one globally cached asset per model id, so the
     * token must live HERE — two forms sharing a model overwrite each other's pose, and each
     * write re-stamps it. See ModelFormRenderer#evaluateChannels. */
    private Object channelsForm;
    private Object channelsEntity;
    private float channelsTransition;
    private long channelsEpoch;
    private int channelsPoseVersion;
    private boolean channelsValid;

    public boolean matchesChannels(Object form, Object entity, float transition, long epoch, int poseVersion)
    {
        return this.channelsValid
            && this.channelsForm == form
            && this.channelsEntity == entity
            && Float.compare(this.channelsTransition, transition) == 0
            && this.channelsEpoch == epoch
            && this.channelsPoseVersion == poseVersion;
    }

    public void stampChannels(Object form, Object entity, float transition, long epoch, int poseVersion)
    {
        this.channelsForm = form;
        this.channelsEntity = entity;
        this.channelsTransition = transition;
        this.channelsEpoch = epoch;
        this.channelsPoseVersion = poseVersion;
        this.channelsValid = true;
    }

    public void clearChannels()
    {
        this.channelsValid = false;
        this.channelsForm = null;
        this.channelsEntity = null;
    }

    /** The model's intrinsic texture from its loader; {@link ModelConfig#texture} overrides it when set. */
    public Link baseTexture;

    /**
     * What the loader had to work around to build this model - a part model it could not find, an
     * attribute it does not support, a second model file in the folder it had to leave out - worded
     * by the loader, one line each. A model that came out wrong looks exactly like one drawn that way,
     * and the console, where the same lines go, is where nobody looks; the model editor shows these.
     */
    public final List<String> warnings = new ArrayList<>();

    /**
     * The {@code .bbs.json} this model was read from, when the model editor may write it back: a
     * cubic model that is a real file in the user's own assets, with nothing compiled in from other
     * files. Null for every other model — one from the jar or a pack, an OBJ, a VOX — and those the
     * editor only configures.
     */
    private Link modelFile;

    /**
     * Per-material default textures, loaded from the model's {@code textures/<material>/}
     * folders (or synthesized as a 1x1 swatch for flat-color materials). Keyed by material
     * name; the empty key is the model's default texture. Used as the static fallback for a
     * material when no animation track overrides it - see {@link #getMaterialTexture}.
     */
    public Map<String, Link> materialTextures = new HashMap<>();

    /** Ordered, distinct list of material names present on the model (for the editor and resolution). */
    public List<String> materials = new ArrayList<>();

    /** The pass list of a model with nothing to tell apart: draw it all, with whatever is bound. */
    private static final List<String> SINGLE_PASS = java.util.Collections.singletonList(null);

    /** The model's {@code config.json} as an editable value tree; the instance reads every setting from here. */
    public final ModelConfig config;

    /** Welds resolved against the model (groups/cubes/corners). Built lazily on first render, kept across frames. */
    private List<WeldBinding> weldBindings;

    public transient Form form;

    public ModelInstance(String id, IModel model, Animations animations, Link texture)
    {
        this.id = id;
        this.model = model;
        this.animations = animations;
        this.baseTexture = texture;
        this.config = new ModelConfig(id);
    }

    @Override
    public IModel getModel()
    {
        return this.model;
    }

    /** The file the model editor writes this model to, or null for a model it may only configure. */
    public Link getModelFile()
    {
        return this.modelFile;
    }

    public void setModelFile(Link modelFile)
    {
        this.modelFile = modelFile;
    }

    /** Whether the model editor may edit the model itself — see {@link #getModelFile()}. */
    public boolean isEditable()
    {
        return this.modelFile != null;
    }

    @Override
    public java.util.Map<String, String> getProceduralBones()
    {
        return this.config.proceduralBones.get();
    }

    @Override
    public Pose getSneakingPose()
    {
        return this.config.getSneakingPose();
    }

    public Pose getDefaultPose()
    {
        return this.config.getDefaultPose();
    }

    @Override
    public Animations getAnimations()
    {
        return this.animations;
    }

    /** Welds resolved against this model, built once. Empty when the model declares none or isn't cubic. */
    public List<WeldBinding> getWeldBindings()
    {
        if (this.weldBindings == null)
        {
            this.weldBindings = new ArrayList<>();

            if (this.model instanceof Model model)
            {
                for (ModelWeld weld : this.config.getWelds())
                {
                    WeldBinding binding = WeldBinding.resolve(model, weld);

                    if (binding != null)
                    {
                        this.weldBindings.add(binding);
                    }
                }
            }
        }

        return this.weldBindings;
    }

    /**
     * Re-resolve welds after the config's weld list was edited: drop the cached bindings (rebuilt on the
     * next render) and refresh the config's derived caches so the new welds take effect.
     */
    public void invalidateWelds()
    {
        this.weldBindings = null;
        this.config.rebuild();
    }

    /**
     * Resolve a material's static default texture: the per-material texture loaded
     * from {@code textures/<material>/} if present, otherwise the supplied fallback
     * (the form/model default texture). Animation tracks layer on top of this at
     * render time (handled by the caller), so this only covers the non-animated default.
     */
    public Link getMaterialTexture(String material, Link fallback)
    {
        Link link = this.materialTextures.get(material);

        return link != null ? link : fallback;
    }

    public String getAnchor()
    {
        String anchor = this.model.getAnchor();
        String anchorGroup = this.config.anchor.get();

        if (anchorGroup.isEmpty() && !anchor.isEmpty())
        {
            return anchor;
        }

        return anchorGroup;
    }

    public void applyConfig(MapType data)
    {
        if (data == null)
        {
            return;
        }

        this.config.fromData(data);
    }

    /* Config accessors — the instance reads all of these from {@link #config}. */

    public Link getTexture()
    {
        Link texture = this.config.getTexture();

        return texture != null ? texture : this.baseTexture;
    }

    public Vector3f getScale()
    {
        return this.config.scale.get();
    }

    public float getUiScale()
    {
        return this.config.uiScale.get();
    }

    public boolean isProcedural()
    {
        return this.config.procedural.get();
    }

    public boolean isCulling()
    {
        return this.config.culling.get();
    }

    public String getPoseGroup()
    {
        String group = this.config.poseGroup.get();

        return group.isEmpty() ? this.id : group;
    }

    public View getView()
    {
        return this.config.getView();
    }

    public Set<String> getDisabledBones()
    {
        return this.config.disabledBones.get();
    }

    public Map<String, String> getFlippedParts()
    {
        return this.config.getFlippedParts();
    }

    public Map<ArmorType, ArmorSlot> getArmorSlots()
    {
        return this.config.getArmorSlots();
    }

    public List<ArmorSlot> getItemsMain()
    {
        return this.config.getItemsMain();
    }

    public List<ArmorSlot> getItemsOff()
    {
        return this.config.getItemsOff();
    }

    public ArmorSlot getFpMain()
    {
        return this.config.getFpMain();
    }

    public ArmorSlot getFpOffhand()
    {
        return this.config.getFpOffhand();
    }

    /**
     * Only BOBJ needs setting up. A cubic Model draws through the immediate CubicCubeRenderer path — in
     * previews via entityCutoutNoCull(adopted texture), in-world via the bbs:core/model layer — so there
     * is no per-group geometry to bake and retain for it. (1.21.1 baked one VAO per group here and drew
     * them through a raw-GL VAO path; that path is gone, and the bake with it.)
     */
    public void setup()
    {
        if (this.model instanceof BOBJModel model)
        {
            Minecraft.getInstance().execute(model::setup);
        }
    }

    /**
     * Cubic geometry is generated on each draw in 1.21.11; edits need no GPU rebake.
     */
    public void rebakeGroups(Collection<ModelGroup> groups)
    {}

    /** Release model resources. */
    public void delete()
    {}

    /* Rendering */

    public void fillStencilMap(StencilMap stencilMap, ModelForm form)
    {
        if (this.model instanceof Model model)
        {
            for (ModelGroup group : model.getOrderedGroups())
            {
                stencilMap.addPicking(form, this.getPickingBone(group.id));
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                stencilMap.addPicking(form, this.getPickingBone(orderedBone.name));
            }
        }
    }

    /**
     * Resolve a bone's name for stencil picking, redirecting it to another bone when the model's
     * config declares an override (e.g. clicking "torso" selecting "low_body" instead). The bone's
     * own geometry still owns the stencil index — only the bone the click resolves to changes.
     */
    private String getPickingBone(String bone)
    {
        return this.config.getPickingOverrides().getOrDefault(bone, bone);
    }

    public void captureMatrices(MatrixCache bones)
    {
        if (this.model instanceof Model model)
        {
            PoseStack stack = new PoseStack();
            CubicMatrixRenderer renderer = new CubicMatrixRenderer(model);

            CubicRenderer.processRenderModel(renderer, null, stack, model);

            for (ModelGroup group : model.getAllGroups())
            {
                Matrix4f matrix = new Matrix4f(renderer.matrices.get(group.index));
                Matrix4f origin = new Matrix4f(renderer.origins.get(group.index));

                matrix.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                matrix.rotateY(MathUtils.PI);
                origin.translate(
                    group.initial.translate.x / 16,
                    group.initial.translate.y / 16,
                    group.initial.translate.z / 16
                );
                origin.rotateY(MathUtils.PI);

                bones.put(group.id, matrix, origin, evaluatedChannelRotation(group.current, group.orient, true));
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            model.getArmature().setupMatrices();

            for (BOBJBone orderedBone : model.getArmature().orderedBones)
            {
                Matrix4f matrix = new Matrix4f();
                Matrix4f origin = new Matrix4f();

                matrix.rotateY(MathUtils.PI).mul(orderedBone.mat);
                origin.rotateY(MathUtils.PI).mul(orderedBone.originMat);

                bones.put(orderedBone.name, matrix, origin, evaluatedChannelRotation(orderedBone.transform, orderedBone.orient, false));
            }
        }
    }

    /**
     * The bone's EVALUATED channel rotation (ZYX euler radians) for the gizmo's
     * additive overlay-editing base, or {@code null} when the render doesn't
     * follow the channels additively: quaternion mode composes multiplicatively,
     * and a composed {@code orient} counts only while it still EQUALS the
     * channel rotation — the first composed layer seeds it FROM the channels
     * (identical by construction), but stacked layers multiply and diverge,
     * and then the additive base model doesn't apply.
     */
    private static Vector3f evaluatedChannelRotation(Transform current, Quaternionf orient, boolean degrees)
    {
        if (current.rotationMode == Transform.RotationMode.QUATERNION)
        {
            return null;
        }

        Vector3f radians = degrees
            ? new Vector3f(
                MathUtils.toRad(current.rotate.x),
                MathUtils.toRad(current.rotate.y),
                MathUtils.toRad(current.rotate.z)
            )
            : new Vector3f(current.rotate);

        if (orient != null)
        {
            Quaternionf channels = Matrices.toQuaternionZYXRadians(radians.x, radians.y, radians.z);

            /* |dot| = cos(θ/2) between the two rotations (double cover); anything
             * under ~1.6° apart means a genuinely multiplicative stack. */
            if (Math.abs(channels.dot(orient)) < 0.9999F)
            {
                return null;
            }
        }

        return radians;
    }

    /**
     * First weld pass: capture the rigid world corners of every welded face with no drawing, then build the seams.
     * Runs a dedicated capture-only renderer that only touches welded cubes (and only their welded face's corners),
     * so it's a light matrix walk over the tree rather than a full per-vertex pass.
     */
    private void captureWelds(List<WeldBinding> bindings, PoseStack stack, Model model, int light, int overlay, StencilMap stencilMap, ShapeKeys keys)
    {
        for (WeldBinding binding : bindings)
        {
            for (WeldBinding.Layer layer : binding.layers)
            {
                layer.resetCapture();
            }
        }

        CubicCubeRenderer capture = new CubicCubeRenderer(light, overlay, stencilMap, keys);

        capture.setWelds(bindings);
        capture.setCaptureOnly(true);
        CubicRenderer.processRenderModel(capture, null, stack, model);

        for (WeldBinding binding : bindings)
        {
            for (WeldBinding.Layer layer : binding.layers)
            {
                layer.computeSeam();
            }
        }
    }

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("BBS/tex");
    private static final java.util.Set<String> TEXTURE_LOGGED = new java.util.HashSet<>();
    /** Sampler0 diagnostic: which texture each material pass feeds the capture, versus what was bound
     *  before and what the material itself names. One line per model+material, capped — the 18:53 report
     *  ("one frame of the whole atlas") can only be judged from these three ids. */
    private static final java.util.Set<String> FALLBACK_LOGGED = new java.util.HashSet<>();

    /**
     * The other half of the texture diagnostic: a material the resolver could not resolve falls
     * through to whatever was bound before, and the model then samples the wrong sheet with no
     * message at all. One line per model+material, capped at eight.
     */
    private static void logFallbackOnce(String key, String material, Link materialLink, Texture lastBound)
    {
        if (FALLBACK_LOGGED.size() >= 8 || !FALLBACK_LOGGED.add(key))
        {
            return;
        }

        Texture linkTex = materialLink == null ? null : BBSModClient.getTextures().getTexture(materialLink);

        LOGGER.info("[BBS tex] material={} link={} resolved=#{} lastBound=#{}", material,
            materialLink == null ? "null" : materialLink.path,
            linkTex == null ? -1 : linkTex.id,
            lastBound == null ? -1 : lastBound.id);
    }

    private static void logTextureOnce(String key, Texture pass, Texture lastBound, Link materialLink, String material)
    {
        if (TEXTURE_LOGGED.size() >= 24 || !TEXTURE_LOGGED.add(key))
        {
            return;
        }

        Texture linkTex = materialLink == null ? null : BBSModClient.getTextures().getTexture(materialLink);

        LOGGER.info("[BBS-TEX] material={} pass=#{} {}x{} lastBound=#{} link=#{} linkSize={}x{} {}",
            material,
            pass == null ? -1 : pass.id, pass == null ? 0 : pass.width, pass == null ? 0 : pass.height,
            lastBound == null ? -1 : lastBound.id,
            linkTex == null ? -1 : linkTex.id,
            linkTex == null ? 0 : linkTex.width, linkTex == null ? 0 : linkTex.height,
            pass == linkTex ? "match" : "MISMATCH");
    }

        /**
     * The materials to draw in turn, or a single null pass — "draw everything, with whatever is
     * bound" — for a model that has no materials to tell apart. The empty name comes first: it is
     * the model's own geometry, drawn with the texture the caller bound.
     */
    private List<String> renderPasses(Function<String, Texture> textureResolver)
    {
        if (textureResolver == null || this.materials.size() <= 1)
        {
            return SINGLE_PASS;
        }

        List<String> passes = new ArrayList<>(this.materials.size() + 1);

        passes.add("");

        for (String material : this.materials)
        {
            if (!material.isEmpty())
            {
                passes.add(material);
            }
        }

        return passes;
    }

    public void render(PoseStack stack, Color color, int light, int overlay, StencilMap stencilMap, ShapeKeys keys, Function<String, Texture> textureResolver)
    {
        if (this.model instanceof Model model)
        {
            List<WeldBinding> bindings = this.getWeldBindings();

            /* 1.21.11: cubic models always take the immediate CPU path ({@link #isVAORendered} is BOBJ-only
             * here), so the 1.21.1 hybrid VAO/CPU split is unnecessary — the welded cubes deform right in
             * CubicCubeRenderer's subdivided quad path. The seams must still be captured first, for the
             * visible draw AND for picking (else a bent welded bone highlights its un-sealed rest silhouette). */
            if (!bindings.isEmpty())
            {
                this.captureWelds(bindings, stack, model, light, overlay, stencilMap, keys);
            }

            CubicCubeRenderer renderProcessor = new CubicCubeRenderer(light, overlay, stencilMap, keys);

            renderProcessor.setColor(color.r, color.g, color.b, color.a);
            renderProcessor.setWelds(bindings);
            /* A material switched off in the material tab drops every cube and mesh that names it. */
            renderProcessor.setMaterialVisibility((material) -> FormMaterialLevels.materialVisible(this.form instanceof ModelForm form ? form : null, material));

            /* One pass per material, each with that material's texture bound: the draw takes its
             * texture from whatever the manager bound last, and an OBJ normalises every material's
             * UVs into ITS OWN texture (the model sheet stays 1x1, see CubicModelLoader), so a
             * single pass would sample every material against one sheet. A model with at most one
             * material keeps its single unfiltered pass. */
            /* The texture this pass bound last. The capture below samples Sampler0 from it, so a leftover
             * atlas binding (GUI, item sheets) can no longer end up as the model's Sampler0 — that is
             * the "one frame of the whole atlas" flash the 2026-12-11 report described. */
            Texture passTexture = null;

            for (String material : this.renderPasses(textureResolver))
            {
                if (material != null && !material.isEmpty())
                {
                    Texture materialTexture = textureResolver.apply(material);

                    if (materialTexture == null)
                    {
                        logFallbackOnce(this.id + "|" + material, material,
                            this.getMaterialTexture(material, this.getTexture()),
                            BBSModClient.getTextures().getLastBound());
                    }

                    if (materialTexture != null)
                    {
                        logTextureOnce(this.id + "|" + material, materialTexture,
                            BBSModClient.getTextures().getLastBound(), this.getMaterialTexture(material, this.getTexture()), material);
                        BBSModClient.getTextures().bindTexture(materialTexture);
                        passTexture = materialTexture;

                        /* The pick pass cuts out against Sampler0, so it follows the same texture —
                         * otherwise a material's UVs would be judged against the form's sheet. */
                        if (stencilMap != null)
                        {
                            BBSPickerRenderer.setSampler0(materialTexture);
                        }
                    }
                }

                renderProcessor.setMaterialFilter(material);

                /* The immediate (non-VAO) cube geometry is built into a QUADS BufferBuilder in ENTITY format,
                 * so the SAME bytes can feed either destination below: the picker (picker_models) or the
                 * translucent queue. RenderSystem.setShader + BufferRenderer.drawWithGlobalProgram no longer
                 * exist in 26.3, which is why both paths consume a recorded mesh instead of an immediate draw. */
                BufferBuilder builder = Tesselator.getInstance().begin(PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
                CubicRenderer.processRenderModel(renderProcessor, builder, stack, model);

                /* The subdivided welded quads are held back in the renderer's patch buffer during
                 * the walk (so a seam gets both of its sides before it is drawn) and only leave it
                 * here — without this the bent bands are simply not emitted. */
                renderProcessor.finish(builder);

                MeshData built = builder.buildOrThrow();

                if (built != null)
                {
                    if (stencilMap != null)
                    {
                        /* Picking pass: draw the index colours (Target + per-vertex bone sub-index in UV2.x)
                         * with the picker_models pipeline into the StencilFormFramebuffer target. The custom
                         * BBSPicker UBO can't ride the immediate RenderLayer path, so it goes through
                         * BBSPickerRenderer; the model-view is identity here (the camera is baked into the
                         * vertices, same as the visible draw above). Target/Sampler0 were set by the renderer. */
                        BBSPickerRenderer.draw(BBSShaders.getPickerModelsProgram(), built, mchorse.bbs_mod.graphics.ViewMatrices.getModelViewMatrix());
                    }
                    else
                    {
                        /* World (or any non-preview) draw.
                         *
                         * ref draws this cubic mesh in place: CubicRenderer.processRenderModel feeds a
                         * buffer and this.drawImmediate(...) submits it right there (ref
                         * ModelInstance.java:704-705). 26.3 forbids that immediate submission, so the same
                         * mesh goes through FormTranslucentQueue, which owns the timing for this port. The
                         * removed WorldMeshLane (an off-screen context replayed at level-pass end) had no ref
                         * counterpart; see docs/BBS2-PORT-NOTES.md. */

                        /* model.culling picks the layer variant. On 1.21.1 it was a global GL toggle
                         * (ModelFormRenderer disabled culling around the whole render when the model
                         * asked for it and restored it afterwards); the pipeline encodes it now.
                         * Depth write stays on: model geometry is solid, so its own semi-transparent
                         * texels must keep occluding the ones behind them even in the deferred pass. */
                        /* ref ModelInstance.java:688 wraps the cubic walk in ModelDrawBatch.begin() and
                         * renders in place. The in-place half is still blocked on a MeshData entry into
                         * ModelVAORenderer (its overloads take a ModelVAO, not a captured mesh), but the
                         * batch half is what removes the per-mesh pass: with a batch open, collect()
                         * answers true and every mesh joins one pass instead of opening its own. */
                        try (ModelDrawBatch batch = ModelDrawBatch.begin())
                        {
                            /* ref renders the cubic mesh right here, inside the batch. FormTranslucentQueue.submit
                             * only ENQUEUES -- its buffer is consumed by flush(), and the world path never reaches
                             * that flush, so every world model was submitted and then dropped. This submits the same
                             * captured mesh through the queue that the engine drains for this pass instead. */
                            RenderType layer = BBSShaders.getBoundModelLayer(
                                new BBSShaders.ModelVariant(FormTranslucentQueue.PASS_SINGLE, true, this.isCulling()));

                            /* Who executes this mesh depends on the phase. In the world the
                             * engine drains BBS' queue inside the borrowed pass; in a UI preview
                             * (picture-in-picture model preview, form/model editor, list thumbnails)
                             * the phase never runs that drain at all -- the mesh was submitted and
                             * silently dropped, which is why every cubic model in an editor preview
                             * stayed invisible while BOBJ/VAO forms in the same viewport drew.
                             * There the engine hands BBS its own collector (FormSammler.aktiv, see
                             * VorschauModellRenderer / MiniaturRenderer), and that is where a mesh
                             * belongs: the owner of the collector draws it. */
                            net.minecraft.client.renderer.SubmitNodeCollector aktivSammler =
                                mchorse.bbs_mod.forms.FormSammler.aktiv();

                            /* CubicRenderer already BAKED `stack` into every vertex position
                             * (CubicCubeRenderer.writeVertex -> stack.last().pose().transform(...)),
                             * while SubmitNodeCollector.submitCustomGeometry snapshots the pose it is
                             * handed and re-applies it at replay time. So the collector must get an
                             * IDENTITY pose in the world phase too: passing `stack` again applies the
                             * camera-relative entity translation, body/form rotation and scale a second
                             * time (S*S*v instead of S*v) - the world morph sits at a wrong spot that
                             * swings with the camera angle. UI previews already used IDENTITY for the
                             * same reason; FormTranslucentQueue and the other MeshReplay callers do too. */
                            boolean vorschau = !mchorse.bbs_mod.client.BBSRendering.isRenderingWorld();
                            PoseStack sammelStapel = new PoseStack();

                            MeshReplay.submit(
                                vorschau && aktivSammler != null
                                    ? aktivSammler
                                    : mchorse.bbs_mod.forms.QueueDispatch.queue(),
                                sammelStapel, layer, built);
                        }
                    }
                }
            }
        }
        else if (this.model instanceof BOBJModel model)
        {
            List<BOBJModelVAO> vaos = model.getVaos();

            if (!vaos.isEmpty())
            {
                stack.pushPose();
                stack.rotate(com.mojang.math.Axis.YP.rotationDegrees(180F));

                model.getArmature().setupMatrices();

                /* ref ModelInstance.java:721-722 wraps this loop in ModelDrawBatch.begin(): without an
                 * open batch ModelVAORenderer's collect() answers false and every mesh opens its own
                 * render pass — one pass per mesh per cell, which both stutters and trips
                 * DrawPassLease's "draws to another framebuffer" refusal inside the PiP pass. */
                try (ModelDrawBatch batch = ModelDrawBatch.begin())
                {
                /* One draw per mesh; bind that mesh's resolved texture (mesh name = material) —
                 * the draw takes its texture from getLastBound(), so the bind slots per-mesh
                 * material textures back in exactly the way 1.21.1 did. */
                for (BOBJModelVAO vao : vaos)
                {
                    /* A mesh IS its material here, so a material switched off in the material tab
                     * takes the whole mesh out of the draw. */
                    if (!FormMaterialLevels.materialVisible(this.form instanceof ModelForm form ? form : null, vao.data.mesh.name))
                    {
                        continue;
                    }

                    if (textureResolver != null)
                    {
                        Texture meshTexture = textureResolver.apply(vao.data.mesh.name);

                        if (meshTexture != null)
                        {
                            BBSModClient.getTextures().bindTexture(meshTexture);
                        }
                    }

                    /* 26.3: das Netz zeichnet nicht mehr selbst -- ModelVAORenderer oeffnet den
                     * Zug. Picking laeuft weiter ueber die Picker-Pipeline (dort gibt es eine
                     * GPU-Variante), sonst die Model-Pipeline mit dem alten culling/depth. */
                    RenderPipeline pipeline = stencilMap != null
                        ? BBSShaders.getPickerModelsProgram()
                        : ModelVAOPipeline.waehlen(this.isCulling(), true);

                    /* ref ModelInstance.java:756: a shared, mutable VAO must be drawn before the next
                     * upload changes its buffers. */
                    ModelDrawBatch.beforeMeshUpdate(vao);

                    /* gpuAllowed bleibt false: dieser Batch repariert nur die Signatur. GPU-Skinning
                     * haengt an der Iris-Durchsetzung und gehoert in die spaetere Layer-Uebernahme;
                     * so zeichnet weiterhin die CPU-gebackene Geometrie wie am 1.21.1-Pfad. */
                    vao.updateMesh(stencilMap, keys, false);
                    ModelVAORenderer.render(pipeline, vao, stack, color.r, color.g, color.b, color.a, light, overlay,
                        BBSModClient.getTextures().getLastBound(), 0, 0F);
                }
                }

                stack.popPose();
            }
        }
    }
}
