package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.lwjgl.glfw.GLFW;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin
{
    @Shadow
    protected Vec2 moveVector;

    private static float getMovementMultiplier(boolean positive, boolean negative)
    {
        return positive == negative ? 0F : (positive ? 1F : -1F);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    public void onTick(CallbackInfo info)
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (
            menu instanceof UIDashboard dashboard &&
            dashboard.getPanels().panel instanceof UIFilmPanel filmPanel &&
            filmPanel.getController().isControlling()
        )
        {
            KeyboardInput input = (KeyboardInput) (Object) this;

            boolean forward = Window.isKeyPressed(GLFW.GLFW_KEY_W);
            boolean back = Window.isKeyPressed(GLFW.GLFW_KEY_S);
            boolean left = Window.isKeyPressed(GLFW.GLFW_KEY_A);
            boolean right = Window.isKeyPressed(GLFW.GLFW_KEY_D);

            float forwardVal = getMovementMultiplier(forward, back);
            float sidewaysVal = getMovementMultiplier(left, right);

            boolean jump = Window.isKeyPressed(GLFW.GLFW_KEY_SPACE);
            boolean sneak = Window.isKeyPressed(GLFW.GLFW_KEY_LEFT_SHIFT);
            boolean sprint = Window.isKeyPressed(GLFW.GLFW_KEY_LEFT_CONTROL);

            input.keyPresses = new Input(forward, back, left, right, jump, sneak, sprint);

            Minecraft.getInstance().options.keyJump.setDown(jump);
            Minecraft.getInstance().options.keyShift.setDown(sneak);

            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.isMovingSlowly())
            {
                sidewaysVal *= 0.3F;
                forwardVal *= 0.3F;
            }

            this.moveVector = new Vec2(sidewaysVal, forwardVal).normalized();

            /* TODO(26.3): the drift dampener this called no longer exists on the controller,
             * and the actor mouse has no replacement for it. The input is still rewritten above
             * (that is the part the film controller needs); the drift dampening waits for the
             * actor-control pass instead of being guessed at here. */
        }
    }
}
