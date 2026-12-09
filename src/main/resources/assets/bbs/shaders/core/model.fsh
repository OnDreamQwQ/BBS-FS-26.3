#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:sample_lightmap.glsl>

/* All three samplers are read here, in the fragment stage, because that is the stage 26.3 reconciles
 * the pipeline's bind group against (see model.vsh). Sampler0 = model texture, Sampler1 = overlay
 * (hurt/creeper flash), Sampler2 = lightmap. */
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) flat in ivec2 overlayUV;
layout(location = 5) flat in ivec2 lightUV;

layout(location = 0) out vec4 fragColor;

/* Two-pass translucency. On 1.21.1 the split rode a mutable `uniform int PassMode`; 26.3 has no
 * mutable uniform, so it is a compile-time define instead and each pass is its own registered
 * RenderPipeline variant (BBSShaders.getModelLayer). Pass 1 keeps only opaque texels (drawn now,
 * writing depth), pass 2 keeps only the semi-transparent ones and is replayed at end of frame
 * sorted far-to-near by FormTranslucentQueue. Passes 3/4 are the same partition made on the
 * TEXTURE's own alpha, so a uniformly faded model still layers internally the way the alpha == 1
 * split does. 0 = single pass. */
#ifndef PASS_MODE
#define PASS_MODE 0
#endif

void main()
{
    vec4 color = texture(Sampler0, texCoord0);

    if (color.a < 0.1)
    {
        discard;
    }

    float texAlpha = color.a;

    color *= vertexColor * ColorModulator;

#if PASS_MODE == 1
    if (color.a < 0.999)
    {
        discard;
    }
#elif PASS_MODE == 2
    if (color.a >= 0.999)
    {
        discard;
    }
#elif PASS_MODE == 3
    if (texAlpha < 0.999)
    {
        discard;
    }
#elif PASS_MODE == 4
    if (texAlpha >= 0.999)
    {
        discard;
    }
#endif

    vec4 overlayColor = texelFetch(Sampler1, overlayUV, 0);
    vec4 lightMapColor = sample_lightmap(Sampler2, lightUV);

    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;

    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
