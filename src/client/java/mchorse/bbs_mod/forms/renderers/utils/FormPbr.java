package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.utils.FormMaterial;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;


/**
 * The PBR sliders' albedo redirection: a material with slider values set gets its own GL copy
 * of the albedo texture, because Iris caches PBR holders BY THE ALBEDO'S GL ID — two forms
 * sharing one texture but with different sliders would otherwise fight over one holder. The
 * variant's key encodes the slider values, so moving a slider naturally lands on a fresh id
 * (and a fresh holder). Iris-only: without a shader pack nothing reads the maps, so the albedo
 * stays the shared original.
 */
public class FormPbr
{
    /**
     * The texture to actually bind as this material's albedo: the PBR variant when the material
     * has sliders set (statically or by an animation track) and Iris is active, the original
     * otherwise. The empty material name is the whole-form level of a single-texture model.
     *
     * <p>The variant is one stable GL copy per material instance; slider edits and ANIMATED
     * sliders re-track the snapshot and invalidate Iris' PBR holder for that id, so the maps
     * regenerate lazily without new albedo copies per value (see {@code IrisUtils#trackPbrVariant}).</p>
     */
    public static Texture resolveAlbedo(ModelForm form, String material, Link link, Texture texture)
    {
        if (form == null || link == null || texture == null || !BBSRendering.isIrisShadersEnabled())
        {
            return texture;
        }

        String materialKey = material == null ? "" : material;
        float[] sliders = sliders(form, materialKey);

        if (sliders == null && !materialKey.isEmpty())
        {
            /* The material says nothing, so the whole-form level speaks for it — that's where a
             * single-material model's sliders live (the tab writes them under the "" key, while
             * the draw asks by the model's real material name). */
            materialKey = "";
            sliders = sliders(form, materialKey);
        }

        if (sliders == null)
        {
            return texture;
        }

        float smoothness = sliders[0];
        float metallic = sliders[1];
        float sss = sliders[2];
        float emission = sliders[3];
        float relief = sliders[4];

        /* The variant copy is the one piece of this design the port cannot carry: the texture manager
         * in this tree has no per-key variant cache (it was FS-side state, and the ref class that ships
         * here never had it), so there is no second GL id to name. Iris keys its PBR holders by the
         * albedo id, which means this material draws with the shared original and no directional bands.
         * Revisit as part of the Iris milestone (docs/BBS2-RENDER-PORT.md). */
        einmalHinweis();

        return texture;
    }

    /** The level's five effective sliders, or null when every one of them is neutral. */
    private static float[] sliders(ModelForm form, String material)
    {
        FormMaterial formMaterial = form.materials.getMaterial(material);
        float[] values = {
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_SMOOTHNESS),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_METALLIC),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_SSS),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_PIXEL_EMISSION),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_RELIEF)
        };

        for (float value : values)
        {
            if (value > 0F)
            {
                return values;
            }
        }

        return null;
    }

    private static float effective(ModelForm form, String material, FormMaterial formMaterial, String property)
    {
        float staticValue = 0F;

        if (formMaterial != null)
        {
            staticValue = switch (property)
            {
                case TrackId.MATERIAL_PROP_SMOOTHNESS -> formMaterial.smoothness.get();
                case TrackId.MATERIAL_PROP_METALLIC -> formMaterial.metallic.get();
                case TrackId.MATERIAL_PROP_SSS -> formMaterial.sss.get();
                case TrackId.MATERIAL_PROP_PIXEL_EMISSION -> formMaterial.pixelEmission.get();
                case TrackId.MATERIAL_PROP_RELIEF -> formMaterial.relief.get();
                default -> 0F;
            };
        }

        return FormMaterialLevels.pbrSlider(form, material, property, staticValue);
    }

    private static boolean gemeldet;

    private static void einmalHinweis()
    {
        if (!gemeldet)
        {
            gemeldet = true;
            System.out.println("[bbs2-render-port] PBR albedo variants are unavailable: this tree has no per-key texture cache, so materials draw with the shared original and no directional bands.");
        }
    }
}
