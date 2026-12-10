#version 450

#include <bbs:texture_model_pick_uniforms.glsl>

uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main()
{
    if (AlphaLock != 0 && texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    float primitive = float(gl_PrimitiveID + 1);
    fragColor = vec4(texCoord, Material > 0.5 ? primitive : -primitive, DrawId);
}
