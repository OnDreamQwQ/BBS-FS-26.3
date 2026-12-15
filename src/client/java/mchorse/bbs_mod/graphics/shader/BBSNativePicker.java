/*
 * Decompiled with CFR 0.152.
 */
package mchorse.bbs_mod.graphics.shader;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import java.util.ArrayList;
import java.util.List;
import mchorse.bbs_mod.graphics.shader.BBSShader;
import mchorse.bbs_mod.graphics.shader.BBSUniform;

public final class BBSNativePicker {
    private static final List<BBSShader> SHADERS = BBSNativePicker.createShaders();

    public static List<BBSShader> all() {
        return SHADERS;
    }

    public static BBSShader get(VertexFormat format, boolean boneIds) {
        int flags = 0;
        for (VertexFormatElement element : format.getElements()) {
            flags |= (switch (element.name()) {
                case "Color" -> 1;
                case "UV0" -> 2;
                case "UV2" -> {
                    if (boneIds) {
                        yield 4;
                    }
                    yield 0;
                }
                default -> 0;
            });
        }
        return SHADERS.get(flags);
    }

    private static List<BBSShader> createShaders() {
        ArrayList<BBSShader> shaders = new ArrayList<BBSShader>();
        for (int flags = 0; flags < 8; ++flags) {
            ArrayList<String> defines = new ArrayList<String>();
            VertexFormat.Builder format = VertexFormat.builder((int)0).addAttribute("Position", GpuFormat.RGB32_FLOAT);
            if ((flags & 1) != 0) {
                defines.add("HAS_COLOR");
                format.addAttribute("Color", GpuFormat.RGBA8_UNORM);
            }
            if ((flags & 2) != 0) {
                defines.add("HAS_TEXTURE");
                format.addAttribute("UV0", GpuFormat.RG32_FLOAT);
            }
            if ((flags & 4) != 0) {
                defines.add("HAS_LIGHT_COORDS");
                format.addAttribute("UV2", GpuFormat.RG32_SINT);
            }
            List<String> samplers = (flags & 2) == 0 ? List.of() : List.of("Sampler0");
            shaders.add(new BBSShader("picker_native_" + flags, "picker_native", format.build(), samplers, defines, BBSUniform.matrix("ModelViewMat", 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f), BBSUniform.matrix("ProjMat", 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f), BBSUniform.integer("Target", 0)));
        }
        return List.copyOf(shaders);
    }
}

