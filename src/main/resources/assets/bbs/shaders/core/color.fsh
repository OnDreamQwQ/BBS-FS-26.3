#version 450

layout(location = 0) in vec4 vertexColor;
#include <bbs:transparency.glsl>

void main()
{
    bbs_write_color(vertexColor);
}
