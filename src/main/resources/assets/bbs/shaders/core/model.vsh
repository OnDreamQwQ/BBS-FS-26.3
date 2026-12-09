#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

/* 26.3 moved the shader preprocessor from Fabric's `#moj_import` to vanilla's `#include`, and it
 * compiles with SPIR-V, so every stage input/output needs an explicit location. The locations here
 * are positional within the pipeline's single vertex binding (see BBSShaders modelPipeline), so they
 * follow the VertexFormat element order, not the semantic names.
 *
 * No samplers in this stage. PipelineBuilder reconciles the pipeline's declared samplers against the
 * FRAGMENT program's reflection, so a sampler that only the vertex stage reads reports as
 * "Unable to find shader defined uniform (Sampler1)" and the whole pipeline fails to compile - which
 * is what left every form black. The overlay and lightmap fetches therefore live in the fragment
 * shader, fed by the flat UV1/UV2 pass-throughs below. */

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
layout(location = 4) flat out ivec2 overlayUV;
layout(location = 5) flat out ivec2 lightUV;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);

    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
    texCoord0 = UV0;
    overlayUV = UV1;
    lightUV = UV2;
}
