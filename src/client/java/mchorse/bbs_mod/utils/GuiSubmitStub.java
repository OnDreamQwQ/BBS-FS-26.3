package mchorse.bbs_mod.utils;

import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Central "explicitly not drawn" stub for the 26.3 submit-node migration.
 *
 * <p>26.3 replaced immediate-mode GUI drawing (draw straight into a buffer, ship it now) with a
 * submit-node model: a renderer hands {@code SubmitNodeCollector} a description of what to draw and
 * the collector draws it later in the frame. BBS's GUI/editor renderers still speak the old model, so
 * the affected call sites are parked here instead of being re-implemented by hand -- a half-ported
 * renderer that draws part of a thing is worse than one that draws nothing, because it looks correct
 * until the frame is inspected.
 *
 * <p>Every parked site reports itself once, naming the family it belongs to, so a missing feature is
 * visible in the log as a missing feature rather than as "nothing happened". Restore order and the
 * original semantics of each family live in {@code docs/GUI-SUBMIT-TODO-26.3.md}.
 */
public final class GuiSubmitStub
{
    private static final Logger LOGGER = LoggerFactory.getLogger("BBS/gui-submit");
    private static final Set<String> REPORTED = new HashSet<>();

    private GuiSubmitStub()
    {}

    public static void noop(String what)
    {
        if (REPORTED.add(what))
        {
            LOGGER.warn("BBS: GUI submit not wired on 26.3 - {} is not drawn (see docs/GUI-SUBMIT-TODO-26.3.md)", what);
        }
    }
}
