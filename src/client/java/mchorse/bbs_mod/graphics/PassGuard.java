package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;

/**
 * Dev-time assertion for the 26.3 rule: <b>while a foreign render pass is open, no new command
 * encoder may be created and no buffer may be written through one.</b>
 *
 * <p>The engine answers this with {@code IllegalStateException: Close the existing render pass
 * before performing additional commands}, but only at the moment it happens, deep inside a draw
 * where the failure reads as "the model doesn't render" (2026-12-12 world log: every form missing
 * because {@code UiLicht.scheibe()} uploaded its UBO inside the level's pass). This guard reports
 * the call site with its first stack frames as soon as BBS code asks for an encoder, so the same
 * class of bug surfaces on our side instead of in a user's log.</p>
 *
 * <p>On by default; {@code -Dbbs.pass.guard=false} silences it. Bounded to a handful of prints so a
 * per-frame offender cannot flood the log.</p>
 */
public final class PassGuard
{
    private static final boolean AN = !"false".equals(System.getProperty("bbs.pass.guard"));
    private static final int GRENZE = 5;
    private static int gemeldet;

    private PassGuard()
    {}

    /** The device's command encoder, after checking that no foreign pass is open. */
    public static CommandEncoder encoder()
    {
        pruefe("createCommandEncoder");

        return RenderSystem.getDevice().createCommandEncoder();
    }

    /** Report the operation if a foreign pass is open (bounded, first frames only). */
    public static void pruefe(String was)
    {
        if (!AN || !NativeDrawPassScope.active() || gemeldet >= GRENZE)
        {
            return;
        }

        gemeldet++;

        StackTraceElement[] stufen = new Throwable().getStackTrace();
        StringBuilder bau = new StringBuilder("[BBS-PASS-GUARD] ").append(was)
            .append(" im fremden Durchgang (").append(NativeDrawPassScope.aktivBeschreiben()).append("):");

        for (int i = 2; i < Math.min(stufen.length, 6); i++)
        {
            bau.append(" <- ").append(stufen[i].getClassName()).append('.').append(stufen[i].getMethodName());
        }

        System.out.println(bau);

        if (gemeldet >= GRENZE)
        {
            System.out.println("[BBS-PASS-GUARD] weitere Meldungen unterdrueckt");
        }
    }
}
