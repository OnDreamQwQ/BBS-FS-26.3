#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <bbs:bbs_pixelart.glsl>

// Textured UI quads (icons, BBS textures, in-panel previews), drawn by the pipeline derived from
// vanilla's GUI_TEXTURED — same vertex shader (minecraft:core/position_tex_color), only the sampling
// differs. Vanilla discards on a.a == 0.0; the smoothed edge lands just above that, so the threshold
// stays where the seam ends.

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = bbs_pixelart(Sampler0, texCoord0) * vertexColor;

    if (color.a < 0.01) {
        discard;
    }

    fragColor = color * ColorModulator;
}
