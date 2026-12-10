#version 450

#include <bbs:film_color_uniforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

vec3 toLinear(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 linear = mix(pow((magnitude + 0.055) / 1.055, vec3(2.4)), magnitude / 12.92, lessThanEqual(magnitude, vec3(0.04045)));

    return sign(color) * linear;
}

vec3 toSRGB(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 srgb = mix(1.055 * pow(magnitude, vec3(1.0 / 2.4)) - 0.055, magnitude * 12.92, lessThanEqual(magnitude, vec3(0.0031308)));

    return sign(color) * srgb;
}

vec3 shiftHue(vec3 color, float degrees)
{
    float high = max(color.r, max(color.g, color.b));
    float low = min(color.r, min(color.g, color.b));
    float chroma = high - low;

    if (chroma < 0.000001)
    {
        return color;
    }

    float hue;

    if (high == color.r)
    {
        hue = (color.g - color.b) / chroma;
    }
    else if (high == color.g)
    {
        hue = 2.0 + (color.b - color.r) / chroma;
    }
    else
    {
        hue = 4.0 + (color.r - color.g) / chroma;
    }

    hue = fract(hue / 6.0 + degrees / 360.0);
    vec3 ramp = clamp(abs(fract(hue + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);

    return low + chroma * ramp;
}

void main()
{
    vec4 source = texture(Sampler0, texCoord);
    vec3 color = source.rgb;

    if (FilterType == 0)
    {
        color = toSRGB(toLinear(color) * exp2(Parameters.x));
    }
    else if (FilterType == 1)
    {
        color = (color - 0.5) * Parameters.y + 0.5 + Parameters.x;
    }
    else if (FilterType == 2)
    {
        if (Parameters.x != 0.0)
        {
            color = shiftHue(color, Parameters.x);
        }

        color = mix(vec3(dot(color, LUMA)), color, Parameters.y);
    }
    else if (FilterType == 3)
    {
        vec3 bias = vec3(Parameters.x * 0.5 + Parameters.y * 0.25, -Parameters.y * 0.25, -Parameters.x * 0.5 + Parameters.y * 0.25);
        vec3 balance = exp2(bias - max(bias.r, max(bias.g, bias.b)));

        color *= balance / dot(balance, LUMA);
    }
    else if (FilterType == 4)
    {
        float range = Parameters.y - Parameters.x;

        if (abs(range) < 0.0001)
        {
            range = range < 0.0 ? -0.0001 : 0.0001;
        }

        vec3 levels = clamp((color - Parameters.x) / range, 0.0, 1.0);

        if (Parameters.z == 0.0)
        {
            color = step(vec3(1.0), levels);
        }
        else
        {
            color = pow(levels, vec3(1.0 / Parameters.z));

            if (Parameters.z < 0.0)
            {
                color = mix(color, vec3(65504.0), equal(levels, vec3(0.0)));
            }
        }
    }
    else if (FilterType == 5)
    {
        float high = max(color.r, max(color.g, color.b));
        float low = min(color.r, min(color.g, color.b));
        float saturation = clamp((high - low) / max(abs(high), 0.0001), 0.0, 1.0);

        color = mix(vec3(dot(color, LUMA)), color, 1.0 + Parameters.x * (1.0 - saturation));
    }

    vec3 result = mix(source.rgb, color, Strength);

    fragColor = vec4(clamp(mix(result, source.rgb, isnan(result)), -65504.0, 65504.0), source.a);
}
