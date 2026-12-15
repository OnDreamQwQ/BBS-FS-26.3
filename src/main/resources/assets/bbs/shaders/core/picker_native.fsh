#version 450

#ifdef HAS_TEXTURE
uniform sampler2D Sampler0;
#endif

layout(location = 0) in float alpha;
layout(location = 1) in vec2 texCoord;
layout(location = 2) flat in int index;
layout(location = 0) out vec4 fragColor;

void main()
{
    float opacity = alpha;
#ifdef HAS_TEXTURE
    opacity *= texture(Sampler0, texCoord).a;
#endif
    if (opacity < 0.1)
    {
        discard;
    }
    fragColor = vec4(float(index & 0xff), float((index >> 8) & 0xff), float((index >> 16) & 0xff), 255.0) / 255.0;
}
