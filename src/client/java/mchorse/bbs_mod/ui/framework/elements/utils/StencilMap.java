package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.utils.Pair;

import java.util.WeakHashMap;
import java.util.Map;

public class StencilMap
{
    public int objectIndex;
    public Map<Integer, Pair<Form, String>> indexMap = new WeakHashMap<>();
    public boolean increment = true;

    /**
     * Der Grundindex der Form, die gerade eingetragen wird — der erste Summand der Kennung.
     * {@code picker_models.fsh} rechnet {@code totalIndex = Modus.y + LichtOverlay.x}: der
     * Formteil reist als Parameter {@code kennung} in den Modell-Block, der Knochenteil wird
     * ins Licht-Attribut gebacken. Festgehalten wird er beim ERSTEN Eintrag einer Form, denn
     * danach zeigt {@link #objectIndex} schon auf den zuletzt vergebenen Wert.
     */
    public int aktuelleBasis;

    /** Erste Widget-Kennung (Rig-Controls, Marker) — der Umriss endet davor. 0 = keine Widgets. */
    public int widgetBasis;

    public void setIncrement(boolean increment)
    {
        this.increment = increment;
    }

    /** Beim ERSTEN Widget-Eintrag rufen — merkt sich die Grenze Knochen/Widgets. */
    public void widgetBeginn()
    {
        if (this.widgetBasis == 0)
        {
            this.widgetBasis = this.objectIndex;
        }
    }

    public void setup()
    {
        /* Pickable form parts start right after every gizmo stencil id so they
         * never share an index with a gizmo handle (the sphere and view ring
         * included), which would otherwise hijack the click. STENCIL_MAX is the
         * highest handle id, so forms begin one past it. */
        this.objectIndex = Gizmo.STENCIL_MAX + 1;
        this.widgetBasis = 0;

        /* Reset map and seed a pair per gizmo handle (move/scale/rotate axes,
         * planes, the trackball sphere and the shared view-plane ring). */
        this.indexMap.clear();

        for (Gizmo.Handle handle : Gizmo.Handle.values())
        {
            this.indexMap.put(handle.index, new Pair<>(null, handle.name().toLowerCase()));
        }
    }

    public void addPicking(Form form)
    {
        this.addPicking(form, "");
    }

    public void addPicking(Form form, String bone)
    {
        if (this.increment)
        {
            this.indexMap.put(this.objectIndex, new Pair<>(form, bone));

            this.objectIndex += 1;
        }
        else
        {
            this.indexMap.put(this.objectIndex, new Pair<>(form, ""));
        }
    }
}