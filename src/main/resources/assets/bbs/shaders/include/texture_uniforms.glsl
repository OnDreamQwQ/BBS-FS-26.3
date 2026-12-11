/* Uniform block of every BBSShader built from a descriptor.
 *
 * BBSShader puts its BBSUniform[] into ONE std140 block called
 * BBSShaderUniforms (see BBSShader.UNIFORM_BLOCK) and transforms ProjMat /
 * ModelViewMat inside that block, so the shader source must declare the block
 * with exactly this order: the offsets are computed in Java, not by the
 * compiler.
 *
 * This file was missing from the port: the shaders included bbs:color_uniforms
 * and bbs:texture_uniforms but only assets/.../shaders/core was copied, so both
 * programs failed to compile with "undeclared identifier" every frame.
 */
layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    vec4 ColorModulator;
};
