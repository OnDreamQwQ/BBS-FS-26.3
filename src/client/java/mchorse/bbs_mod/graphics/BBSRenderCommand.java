/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4fc;

public interface BBSRenderCommand {
    public void render(CommandEncoder var1, GpuTextureView var2, GpuTextureView var3, ScreenRectangle var4);

    default public BBSRenderCommand transform(Matrix4fc projection, Matrix4fc modelView) {
        throw new UnsupportedOperationException("This draw command cannot be transformed");
    }
}

