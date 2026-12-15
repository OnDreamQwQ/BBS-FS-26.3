package mchorse.bbs_mod.ui.forms.editors.utils;

import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.level.pathfinder.Target;
import com.mojang.blaze3d.systems.RenderSystem;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.render.picker.BBSPickerRenderer;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoInteraction;
import mchorse.bbs_mod.ui.utils.GizmoViewport;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.graphics.Standbild;

import java.util.function.Supplier;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
public class UIPickableFormRenderer extends UIFormRenderer implements GizmoViewport
{
    public UIFormEditor formEditor;

    private boolean update;

    private StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private StencilMap stencilMap = new StencilMap();

    private final GizmoInteraction gizmo = new GizmoInteraction(this);

    private IEntity target;
    private Supplier<Boolean> renderForm;

    public UIPickableFormRenderer(UIFormEditor formEditor)
    {
        this.formEditor = formEditor;
    }

    public void updatable()
    {
        this.update = true;
    }

    public StencilFormFramebuffer getStencil()
    {
        return this.stencil;
    }

    public void setRenderForm(Supplier<Boolean> renderForm)
    {
        this.renderForm = renderForm;
    }

    public IEntity getTargetEntity()
    {
        return this.target == null ? this.entity : this.target;
    }

    public void setTarget(IEntity target)
    {
        this.target = target;
    }

    private void ensureFramebuffer()
    {
        this.stencil.setup(Link.bbs("stencil_form"));
        this.stencil.resizeGUI(this.area.w, this.area.h);
    }

    @Override
    public void resize()
    {
        super.resize();

        this.ensureFramebuffer();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.formEditor.clickViewport(context, this.stencil))
        {
            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.gizmo.mouseReleased(context))
        {
            return true;
        }

        return super.subMouseReleased(context);
    }

    public GizmoInteraction getGizmoInteraction()
    {
        return this.gizmo;
    }

    @Override
    public StencilFormFramebuffer getGizmoStencil()
    {
        return this.stencil;
    }

    @Override
    public Matrix4f getGizmoProjection()
    {
        /* BBS axes are handed to Gizmo and not set as the render projection: the gizmo's vertices
         * are built in BBS depth convention, so the matrix goes through Projektion.umgekehrt exactly
         * as in ref (UIPickableFormRenderer:142). Without it the handles land at the wrong depth
         * and get clipped or scaled by the vanilla range. */
        return mchorse.bbs_mod.graphics.Projektion.umgekehrt(this.camera.projection);
    }

    @Override
    public Area getGizmoArea()
    {
        return this.area;
    }

    @Override
    public boolean startGizmo(UIContext context, int stencilIndex)
    {
        return this.formEditor.startGizmo(context, stencilIndex);
    }

    @Override
    public void pickGizmoForm(UIContext context, Form form, String bone)
    {
        this.formEditor.pickFormFromRenderer(new Pair<>(form, bone));
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        this.formEditor.preFormRender(context, this.form);

        if (this.renderForm == null || this.renderForm.get())
        {
            /* The model is QUEUED, not drawn: an immediately opened pass lands before the whole
             * GUI in 26.3 and the panel background paints over it (same cause as the panel
             * preview, see UIFormRenderer). The gizmo and the picking pass below stay immediate
             * on purpose -- the reference keeps them on their own paths, they are UI state and
             * not part of the picture. */
            /* Camera-only view; the live GUI pose places the blitted texture below. */
            Matrix4f pose = new Matrix4f(this.createCameraStack().last().pose());
            net.minecraft.client.gui.navigation.ScreenRectangle flaeche =
                mchorse.bbs_mod.ui.framework.UISkala.nachMinecraft(this.area, context);
            net.minecraft.client.gui.navigation.ScreenRectangle sichtbar =
                mchorse.bbs_mod.ui.framework.UISkala.sichtbar(flaeche, this.area, context);

            if (sichtbar != null)
            {
                context.batcher.bildImBild(new mchorse.bbs_mod.ui.framework.elements.utils.vorschau.VorschauModellZustand(
                    this.form, this.target == null ? this.entity : this.target, this.camera,
                    new Matrix4f(this.camera.projection), pose,
                    Standbild.uebergang(context.getTransition()),
                    flaeche.left(), flaeche.top(), flaeche.right(), flaeche.bottom(),
                    sichtbar, flaeche));
            }

            if (this.form.hitbox.get())
            {
                this.renderFormHitbox(context);
            }
        }

        /* Context for the PICKING pass only (further down): that pass is immediate on purpose, as
         * in the reference. The visible model travels through the picture-in-picture state above. */
        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.PREVIEW, this.target == null ? this.entity : this.target, this.createCameraStack(), LightTexture.pack(15, 15), OverlayTexture.NO_OVERLAY, context.getTransition())
            .camera(this.camera)
            .modelRenderer(context.getTick());

        /* Keep the gizmo the same on-screen size as in the film preview (see
         * Gizmo#setViewportHeight); set before both the visual (renderAxes) and the
         * stencil pass below so the drawn handles and their pick hitbox match. */
        Gizmo.INSTANCE.setViewportHeight(this.area.h);

        this.renderAxes(context);

        /* Picking pass: render the form a second time with the picker shaders into the off-screen
         * StencilFormFramebuffer — each bone of a model form gets a unique index colour (Target + per-vertex
         * sub-index) — then read back the pixel under the cursor to resolve the hovered form/bone. The picker
         * draw is driven by BBSPickerRenderer through an explicit render pass targeting the stencil colour/depth
         * (set in stencil.apply), so it lands in the readable stencil texture rather than the preview FBO.
         * Hover-gated so the second render only runs when the cursor is over the viewport. */
        if (this.area.isInside(context))
        {
            /* Alignment fix (1.21.11): size the picking texture to the SAME pixel dimensions as the visible
             * model's preview FBO (viewportW/viewportH, the rx/ry-scaled area) instead of getGUIScale(). The
             * model FBO is sized by setupViewport's rx = round(window.W / menu.W); the stencil's resizeGUI used
             * getGUIScale() instead, which can diverge from rx (custom BBSSettings.userIntefaceScale, or "auto"
             * MC scale where getGuiScale().getValue() != the effective factor). When the two scales differ the
             * picker draws into a differently-sized texture than the model FBO, and the recoloured highlight —
             * blitted over the SAME this.area — no longer lands on the bone. Binding the stencil to the FBO's
             * exact pixel size makes picking texture == model FBO, so the 1:1 recolour aligns. */
            int vpw = Math.max(1, this.viewportW);
            int vph = Math.max(1, this.viewportH);

            this.stencil.resize(vpw, vph);

            /* No viewport to remember here (unlike 1.21.1, which bound the pick framebuffer raw):
             * the picker draws through a 1.21.11 render pass onto BBSPickerRenderer's target, which
             * owns its own viewport and leaves the UI's alone. */
            this.stencilMap.setup();
            /* The pick pass draws immediately in the UI phase, where the engine's projection is the
             * GUI ortho, while the picker vertices carry the preview camera's view. Give the picker
             * draws the preview projection explicitly (same matrix as the visible gizmo). */
            mchorse.bbs_mod.client.render.picker.BBSPickerRenderer.setProjectionOverride(this.getGizmoProjection());
            this.stencil.apply();

            FormUtilsClient.render(this.form, formContext.stencilMap(this.stencilMap));

            /* Gizmo handle picking: re-draw the gizmo into the stencil AFTER the form so the handle ids overwrite
             * the form/bone ids where they overlap (the handles must win the pick — faithful to the original
             * depth-test-disabled gizmo stencil). This whole block runs inside the preview capture bracket (removed in 2c-4), so
             * the perspective preview projection and identity global model-view are still active here — the same
             * frame the visible gizmo (renderAxes, below) draws in, so the pick aligns 1:1 with it. Matrix stack is
             * built exactly as renderAxes does (stripScale of the editor origin).
             * Skip the gizmo's pick stencil while the hide-gizmo key is held (merged 1.21.1 feature), so its
             * handles can't be clicked when hidden; form-part picking (rendered above) stays intact. */
            if (UIBaseMenu.renderAxes && !UIBaseMenu.isHideGizmoHeld())
            {
                Matrix4f gizmoMatrix = this.formEditor.getOrigin(context.getTransition());

                /* 1.21.11: the preview pass sets the perspective projection but leaves the GLOBAL model-view
         * IDENTITY, so every draw has to bake `camera.view * translate(-camera.pos) * transform` into its
         * own vertices — that is exactly what createCameraStack() returns, and what the ground grid and the
         * model geometry already use. Starting from a bare `new PoseStack()` left this geometry in raw
         * model space: it landed at the camera origin, i.e. nowhere on screen. */
                PoseStack gizmoStack = this.createCameraStack();

                gizmoStack.pushPose();

                if (gizmoMatrix != null)
                {
                    MatrixStackUtils.scale(gizmoStack, MatrixStackUtils.stripScale(gizmoMatrix));
                }

                /* Reorient the pick stencil into the active space to match the visual (renderAxes),
                 * so hovering a ring lands where it's drawn. */
                Gizmo.INSTANCE.reorientForSpace(gizmoStack, this.formEditor.getGizmoSpace(), this.camera.view, this.getSceneAxes());
                Gizmo.INSTANCE.renderStencil(gizmoStack);
                gizmoStack.popPose();
            }

            /* Pick-read with the SAME scale the stencil was sized at: map the cursor (in GUI units, relative to
             * the area, V-flipped for the bottom-up texture) to picking-texture pixels via vpw/area.w & vph/area.h
             * — NOT getGUIScale() — so the sampled texel matches the resized texture. The radius carries the
             * merged 1.21.1 gizmo hover tolerance, converted into that same picking-texture scale. */
            float px = (context.mouseX - this.area.x) / (float) this.area.w * vpw;
            float py = (this.area.h - context.mouseY + this.area.y) / (float) this.area.h * vph;
            int radius = Math.round(BBSSettings.gizmoHoverTolerance.get() * (vpw / (float) Math.max(1, this.area.w)));

            this.stencil.pick((int) px, (int) py, radius, Gizmo.STENCIL_MAX);
            this.stencil.unbind(this.stencilMap);
            mchorse.bbs_mod.client.render.picker.BBSPickerRenderer.setProjectionOverride(null);
        }
        else
        {
            this.stencil.clearPicking();
        }

        /* The visible gizmo: queued into the UI pass, after the picking pass and before update
         * (ref UIPickableFormRenderer:275-280). */
        if (UIBaseMenu.shouldRenderAxes())
        {
            this.gizmo.renderGizmo(context);
        }

        this.gizmo.update(context);
    }

    private void renderAxes(UIContext context)
    {
        Matrix4f matrix = this.formEditor.getOrigin(context.getTransition());
        /* 1.21.11: the preview pass sets the perspective projection but leaves the GLOBAL model-view
         * IDENTITY, so every draw has to bake `camera.view * translate(-camera.pos) * transform` into its
         * own vertices — that is exactly what createCameraStack() returns, and what the ground grid and the
         * model geometry already use. Starting from a bare `new PoseStack()` left this geometry in raw
         * model space: it landed at the camera origin, i.e. nowhere on screen. */
        PoseStack stack = this.createCameraStack();

        stack.pushPose();

        if (matrix != null)
        {
            MatrixStackUtils.scale(stack, MatrixStackUtils.stripScale(matrix));
        }

        /* Reorient the drawn gizmo into the active space (the preview's own scene
         * axes for GLOBAL, screen axes for VIEW); LOCAL leaves it on the bone's
         * own axes. Kept in lockstep with the pick stencil above. The scene axes
         * are the renderer's transform ({@link UIModelRenderer#getSceneAxes}):
         * identity in a plain preview, the model block's own rotation when the
         * block is edited immersively — GLOBAL must follow the container the
         * form is drawn inside, or it points off the scene the user sees. */
        Gizmo.INSTANCE.reorientForSpace(stack, this.formEditor.getGizmoSpace(), this.camera.view, this.getSceneAxes());

        /* Capture the placement only — the visible handles are drawn in the UI pass through
         * GizmoInteraction#renderGizmo below. An immediate draw lands under the whole GUI and is
         * painted over (ref UIPickableFormRenderer renderAxes: same regression, same fix). */
        if (UIBaseMenu.shouldRenderAxes())
        {
            Gizmo.INSTANCE.captureVisual(stack);
        }

        stack.popPose();
    }

    private void renderFormHitbox(UIContext context)
    {
        float hitboxW = this.form.hitboxWidth.get();
        float hitboxH = this.form.hitboxHeight.get();
        float eyeHeight = hitboxH * this.form.hitboxEyeHeight.get();

        /* Same camera-baking requirement as the gizmo above: the hitbox boxes are world-space geometry
         * drawn into the preview pass, so they start from the camera stack, not a bare one. */
        PoseStack stack = this.createCameraStack();

        /* Draw look vector */
        final float thickness = 0.01F;
        Draw.renderBox(stack, -thickness, -thickness + eyeHeight, -thickness, thickness, thickness, 2F, 1F, 0F, 0F);

        /* Draw hitbox */
        Draw.renderBox(stack, -hitboxW / 2, 0, -hitboxW / 2, hitboxW, hitboxH, hitboxW);
    }

    @Override
    protected void update()
    {
        super.update();

        if (this.update && this.form != null)
        {
            this.form.update(this.entity);
        }
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.gizmo.renderSphereHighlight(context);
        this.gizmo.renderReadout(context);

        if (!this.stencil.hasPicked())
        {
            /* An armed eyedropper over empty space explains itself at the cursor;
             * over a bone the regular pick card below already names the catch. */
            if (this.formEditor.isBonePicking() && this.area.isInside(context))
            {
                context.batcher.textCard(UIKeys.BONE_PICKER_CLICK_BONE.get(), context.mouseX + 12, context.mouseY + 8);
            }

            return;
        }

        int index = this.stencil.getIndex();
        Pair<Form, String> pair = this.stencil.getPicked();

        /* Highlight the hovered form/bone: recolour the pixels of the picking texture whose encoded index equals
         * the picked index with BBSSettings.stencilHighlightColor (faithful to the 1.21.1 Target/HighlightColor
         * + texturedBox path). The recolour runs in an off-screen pass that carries the custom BBSPicker UBO (it
         * can't ride the immediate RenderLayer/texturedBox path); the result is then blitted back over the
         * viewport through the recorded two-phase-GUI texturedBox path (FBO-style V-flip), so it survives the
         * deferred GUI flush. */
        int color = BBSSettings.stencilHighlightColor.get();

        /* Alignment fix (1.21.11): build the highlight target at the SAME pixel size as the picking texture /
         * visible model FBO (viewportW/viewportH), so the recolour is a 1:1 copy of the picking texture and the
         * blit over this.area lands exactly where the model (also blitted over this.area at the same FBO size)
         * is. The previous getGUIScale()-derived size (area.w*scale) could differ from the FBO's rx/ry scale,
         * offsetting the highlight. */
        int hw = Math.max(1, this.viewportW);
        int hh = Math.max(1, this.viewportH);

        if (BBSPickerRenderer.drawHighlight(this.stencil.getPickColorView(),
            this.stencil.ensureHighlightTarget(this.stencil.getPickWidth(), this.stencil.getPickHeight()),
            this.stencil.getPickWidth(), this.stencil.getPickHeight(), index, color))
        {
            int vw = this.stencil.getHighlightWidth();
            int vh = this.stencil.getHighlightHeight();

            context.batcher.texturedBox(this.stencil.getHighlightGlId(), Colors.WHITE,
                this.area.x, this.area.y, this.area.w, this.area.h, 0, vh, vw, 0, vw, vh);
        }

        if (pair != null && pair.a != null)
        {
            String label = pair.a.getFormIdOrName();

            if (!pair.b.isEmpty())
            {
                label += " - " + pair.b;
            }

            context.batcher.textCard(label, context.mouseX + 12, context.mouseY + 8);
        }
    }

    @Override
    protected void renderGrid(UIContext context)
    {
        if (this.renderForm == null || this.renderForm.get())
        {
            super.renderGrid(context);
        }
    }
}
