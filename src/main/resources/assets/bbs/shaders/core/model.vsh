#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

/* Sampler1 (overlay) and Sampler2 (lightmap) are sampled HERE, in the vertex stage, exactly like
 * vanilla's entity pair: entity.vsh samples both and ships the results to the fragment stage as
 * varyings, entity.fsh then declares only Sampler0. The stage split alone does not make the pipeline
 * compile, though — samplers are not owned by a stage as far as the engine is concerned. What matters
 * is that every SPIR-V descriptor name is present in the pipeline's bind-group layouts, and
 * ENTITY_SNIPPET only carries Sampler0 and Sampler2, so BBSShaders#modelPipeline has to add
 * BindGroupLayouts.SAMPLER1 explicitly (26.3 does this per pipeline, the way RenderPipelines builds
 * ENTITY_SOLID). A Sampler1 the layout does not declare is what produced "Unable to find shader
 * defined uniform (Sampler1)" and left every form black.
 * 26.3 compiles with SPIR-V, so every stage in/out needs an explicit location; the input locations
 * follow the VertexFormat element order. */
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
    /* 26.3 samples the lightmap through minecraft:sample_lightmap, exactly like vanilla's entity.vsh and
 * like the reference mod (bbs:bbs_model.glsl path): the helper clamps the 0..240 packed UV into the
 * 16x16 lightmap with the half-texel offset. texelFetch(Sampler2, UV2 / 16) used to land on the right
 * texel on 1.21.1 but bypasses that convention. */
    lightMapColor = sample_lightmap(Sampler2, UV2);
}
