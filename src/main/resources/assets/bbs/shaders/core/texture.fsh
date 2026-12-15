#version 450

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord;
uniform sampler2D Sampler0;
#include <bbs:transparency.glsl>

void main()
{
    vec4 color = texture(Sampler0, texCoord);

#ifdef BBS_UNPREMULTIPLY
    color.rgb = color.a > 0.0 ? color.rgb / color.a : vec3(0.0);
#endif

    bbs_write_color(color * vertexColor);
}
