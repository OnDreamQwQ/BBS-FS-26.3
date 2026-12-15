#version 450

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <bbs:transparency.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 texCoord0;

void main()
{
    vec4 color = texture(Sampler0, texCoord0) * ColorModulator;

    if (color.a < 0.1)
    {
        discard;
    }

    float fade = (1.0 - total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd)) * GlintAlpha;
    vec3 contribution = color.rgb * fade;

    bbs_write_color(vec4(contribution * contribution, 1.0));
}
