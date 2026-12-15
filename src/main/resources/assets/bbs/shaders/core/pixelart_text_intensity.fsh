#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <bbs:bbs_pixelart.glsl>

// The single-channel half of the pair: the unicode font's glyphs carry coverage in red and nothing in
// the other channels, so the smoothing is done on that one channel and splatted (vanilla's .rrrr).

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = vec4(bbs_pixelart_intensity(Sampler0, texCoord0)) * vertexColor * ColorModulator;

    if (color.a < 0.01) {
        discard;
    }

    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
