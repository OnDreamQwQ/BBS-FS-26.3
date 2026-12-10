#version 450

#include <bbs:texture_model_brush_uniforms.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;


layout(location = 0) out vec2 texCoord;
layout(location = 1) out vec4 projected;

void main()
{
    projected = CameraProjection * ModelViewMat * vec4(Position, 1.0);
    gl_Position = projected;
    texCoord = UV0;
}
