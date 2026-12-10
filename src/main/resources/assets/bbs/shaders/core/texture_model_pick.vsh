#version 450

#include <bbs:texture_model_pick_uniforms.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;


layout(location = 0) out vec2 texCoord;

void main()
{
    gl_Position = CameraProjection * ModelViewMat * vec4(Position, 1.0);
    texCoord = UV0;
}
