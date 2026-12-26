#version 330
#extension GL_ARB_separate_shader_objects : require
// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

// Frost on windows. The texture's alpha says when each texel frosts over as the frost grows (0 first, 1 never); the
// vertex alpha says how far it has grown there. A texel is shown once the frost has grown past it, with a soft edge
// as wide as a texel on screen, so it neither shimmers far off nor shows steps close up. Crystals are brighter and
// more solid than the haze between them. The color is written premultiplied, for blending "over" (ONE,
// ONE_MINUS_SRC_ALPHA). It fades out toward the edge of the
// range windows frost in (FADE_DISTANCE, set by the pipeline), and into the fog.
//
// Along the frame (FrameFrost) the vertex color says more: blue, how thickly the frost is packed, the haze turning
// solid toward 1; green, the height over the window's bottom edge in the sill snow's heights, over SNOW_RANGE; red, how
// far from the window's sides, as a share of the width the snow rises over into the corners. The snow's top is worked
// out here, rising into the corners and wavering along the sill, so its line is smooth whatever the grid. The overall
// style's corners are (1, 1, 0): no snow, nothing packed.
//
// Drawn after the translucent blocks with no depth test of its own: tested
// here against a copy of the scene's depth from before them, so water or stained glass in front of the frost doesn't
// hide it, while what is solid still does. Both depths come from the same projection, so they are compared as they are
// (the depth is reversed: nearer is larger).

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DepthSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 texCoord0;
layout(location = 3) in vec4 vertexColor;
layout(location = 4) in vec3 lightColor;

layout(location = 0) out vec4 fragColor;

// How solid the haze, the brightest crystals and the frost packed against a frame are
const float HAZE_ALPHA = 0.3;
const float CRYSTAL_ALPHA = 0.85;
const float PACKED_ALPHA = 0.9;
// The frost's color, before light: a little blue
const vec3 FROST_TINT = vec3(0.88, 0.94, 1.0);
// The snow on the sill: how solid, its color before light, and how much darker it is where it meets the sill
const float SNOW_ALPHA = 0.96;
const vec3 SNOW_TINT = vec3(0.95, 0.97, 1.0);
const float SNOW_SHADE = 0.8;

// How the snow's top rises and falls along the sill, about -1 to 1: two waves, a block's few bumps and finer ones
float wobble(float along) {
    return 0.6 * sin(along * 37.0) + 0.4 * sin(along * 91.0 + 1.3);
}

void main() {
    if (gl_FragCoord.z < texelFetch(DepthSampler, ivec2(gl_FragCoord.xy), 0).r) {
        discard;
    }
    vec4 frost = texture(Sampler0, texCoord0);

    // The frost
    float grown = vertexColor.a;
    float thick = vertexColor.b;
    float soft = fwidth(frost.a) + 0.02;
    float cover = 1.0 - smoothstep(grown - soft, grown + soft, frost.a);
    // Where nothing has grown yet, no frost at all, however soft the edge
    cover *= smoothstep(0.0, 0.05, grown);
    float haze = mix(HAZE_ALPHA, PACKED_ALPHA, thick);
    float frostAlpha = cover * mix(haze, max(haze, CRYSTAL_ALPHA), smoothstep(0.3, 1.0, frost.r));
    vec3 frostColor = FROST_TINT * mix(0.75, 1.0, max(frost.r, 0.7 * thick));

    // The snow on the sill
    float height = vertexColor.g * SNOW_RANGE;
    float corner = 1.0 - vertexColor.r;
    float top = 1.0 + SNOW_RISE * corner * corner + SNOW_WOBBLE * wobble(texCoord0.x);
    float edge = fwidth(height) + 0.03;
    float snowAlpha = SNOW_ALPHA * (1.0 - smoothstep(top - edge, top + edge, height));
    vec3 snowColor = SNOW_TINT * mix(SNOW_SHADE, 1.0, smoothstep(0.0, top, height)) * mix(0.92, 1.0, frost.r);

    // Snow over frost
    float alpha = snowAlpha + frostAlpha * (1.0 - snowAlpha);
    if (alpha <= 0.0) {
        discard;
    }
    vec3 color = (snowColor * snowAlpha + frostColor * frostAlpha * (1.0 - snowAlpha)) / alpha;

    alpha *= ColorModulator.a;
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    alpha *= 1.0 - smoothstep(0.0, 1.0, fog);
    alpha *= 1.0 - smoothstep(FADE_DISTANCE * 0.75, FADE_DISTANCE, sphericalVertexDistance);
    if (alpha <= 0.004) {
        discard;
    }
    color *= lightColor * ColorModulator.rgb;
    fragColor = vec4(color * alpha, alpha);
}
