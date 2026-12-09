#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

/* Sampler1 (overlay) and Sampler2 (lightmap) belong to the VERTEX stage here: the entity bind group
 * puts them on that stage and vanilla's entity.vsh samples both, shipping the results to the fragment
 * stage as varyings. Declaring/sampling them in the fragment stage instead makes PipelineBuilder
 * report "Unable to find shader defined uniform (Sampler1)" and the whole pipeline fail to compile,
 * which is what left every form black. 26.3 compiles with SPIR-V, so every stage in/out needs an
 * explicit location; the input locations follow the VertexFormat element order. */
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out vec4 overlayColor;
layout(location = 5) out vec4 lightMapColor;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);

    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
    texCoord0 = UV0;
    overlayColor = texelFetch(Sampler1, UV1, 0);
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
}
