/* Uniform block of the picker program (BBSNativePicker).
 *
 * Same std140 block as every other BBSShader: BBSNativePicker declares
 * ModelViewMat, ProjMat and the int Target in this order, and the offsets are
 * computed in Java, so the declaration order is a contract.
 */
layout(std140) uniform BBSShaderUniforms
{
    mat4 ModelViewMat;
    mat4 ProjMat;
    int Target;
};
