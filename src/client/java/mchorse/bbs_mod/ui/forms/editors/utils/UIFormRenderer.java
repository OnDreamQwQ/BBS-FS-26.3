package mchorse.bbs_mod.ui.forms.editors.utils;

import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;

import mchorse.bbs_mod.api.client.events.FormPreviewEvents;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import mchorse.bbs_mod.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;

public class UIFormRenderer extends UIModelRenderer
{
    public Form form;

    @Override
    protected void renderUserModelOverlay(UIContext context)
    {
        FormPreviewEvents.OVERLAY.invoker().render(this, context);
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        /* 1.21.11 render: seed the per-vertex PoseStack with the camera model-view (createCameraStack)
         * so the cubic geometry lands in view space; the global model-view stays identity + perspective
         * projection is set in ModelPreviewRenderer.begin. */
        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.PREVIEW, this.entity, this.createCameraStack(), LightTexture.pack(15, 15), OverlayTexture.NO_OVERLAY, context.getTransition())
            .camera(this.camera)
            .modelRenderer(context.getTick());

        FormUtilsClient.render(this.form, formContext);
    }
}