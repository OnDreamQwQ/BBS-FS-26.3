#version 450

#include <bbs:picker_native_uniforms.glsl>

layout(location = 0) in vec3 Position;
#ifdef HAS_COLOR
layout(location = 1) in vec4 Color;
#endif
#ifdef HAS_TEXTURE
layout(location = 2) in vec2 UV0;
#endif
#ifdef HAS_LIGHT_COORDS
layout(location = 4) in ivec2 UV2;
#endif

layout(location = 0) out float alpha;
layout(location = 1) out vec2 texCoord;
layout(location = 2) flat out int index;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    alpha = 1.0;
    texCoord = vec2(0.0);
    index = Target;
#ifdef HAS_COLOR
    alpha = Color.a;
#endif
#ifdef HAS_TEXTURE
    texCoord = UV0;
#endif
#ifdef HAS_LIGHT_COORDS
    index += UV2.x;
#endif
}
