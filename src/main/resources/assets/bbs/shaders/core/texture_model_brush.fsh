#version 450

#include <bbs:texture_model_brush_uniforms.glsl>

uniform sampler2D BrushMask;
uniform sampler2D SurfaceDepth;

layout(location = 0) in vec2 texCoord;
layout(location = 1) in vec4 projected;
layout(location = 0) out vec4 fragColor;

void main()
{
    vec3 ndc = projected.xyz / projected.w;
    vec2 screen = ndc.xy * 0.5 + 0.5;
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    float depth = ndc.z;
#else
    float depth = ndc.z * 0.5 + 0.5;
#endif
    float surfaceDepth = texture(SurfaceDepth, screen).r;
    vec2 texel = fract(texCoord) * TextureSize;
    vec2 maskPixel = floor(texel) - BrushOrigin;
    vec2 maskSize = vec2(textureSize(BrushMask, 0));

    if (projected.w <= 0.0 || abs(depth - surfaceDepth) > 0.000002 || any(lessThan(maskPixel, vec2(0.0))) || any(greaterThanEqual(maskPixel, maskSize)))
    {
        discard;
    }

    float strength = texture(BrushMask, (maskPixel + 0.5) / maskSize).r;

    if (strength <= 0.0)
    {
        discard;
    }

    fragColor = vec4(BrushColor.rgb, BrushColor.a * strength);
}
