package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;

/**
 * The ref splits the crowd pass here: it hands the form to the bbstools native instanced draw
 * (com.afrobama.bbstools...fastpath) and to vitrail's actor/shadow frames before falling back to
 * the ordinary submit.
 *
 * bbs2-render-port: neither is available in this port. The fastpath branch needs
 * Tier2hInstancedDraw's native pipeline (an external native library, which this port must not
 * introduce) and vitrail is not bundled at all, so both branches are disabled here. The plain
 * submit below is exactly the fallback the ref itself takes when either feature is inactive.
 */
public final class NativeCrowdPreparation
{
    private static boolean gemeldet;

    private NativeCrowdPreparation()
    {}

    public static void renderOrCollect(Form form, FormRenderingContext context)
    {
        if (!gemeldet)
        {
            gemeldet = true;
            org.slf4j.LoggerFactory.getLogger("bbs2-render-port").info(
                "BBS2 render port: native crowd collection and vitrail frames are disabled -- forms render through the plain submit");
        }

        FormUtilsClient.render(form, context);
    }
}
