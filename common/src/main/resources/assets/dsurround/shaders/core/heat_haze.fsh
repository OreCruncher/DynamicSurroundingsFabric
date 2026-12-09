#version 330
#extension GL_ARB_separate_shader_objects : require
// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

// Heat haze: the scene drawn again from a copy of itself, each pixel read from a little way off, mostly up and down, by
// noise rising through it. The air between the camera and what a pixel shows bends its light, so the further it is the
// more it wavers: nothing within NEAR blocks, half of it by about FALLOFF more. The noise is laid over the directions
// around the camera (a cell every 2 degrees), not the screen, so it stays put as the view turns rather than looking
// stuck to the glass. A pixel whose bent read lands on something well nearer (a post in front of lava) keeps its own
// color, so the far side doesn't bleed over the edges of what is in front of it.
//
// Two kinds of hot air: the dimension's and the hot biomes', everywhere (the Nether, a desert at noon), and the layer
// over hot surfaces around the camera (lava, magma: HeatField, a texel a column in HeatGrid). The line of sight is
// marched through that layer, the part of it between the lowest bottom and the top of the air over the highest
// surface, and bends by how much hot air it passed: looking across a lava lake wavers more than looking down into a
// pool. Under a lavafall the hot air reaches down the whole fall, to where it lands, so the air beside it wavers too.
//
// Positions are relative to the camera. The depth is reversed: near is 1, the sky 0.

#include <dsurround:heat_haze.glsl>

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D NoiseSampler;
// The hot surfaces: red the heat, green the surface's height and blue the bottom of the hot air (lower than the
// surface under a lavafall) above GridBase, in HeightRange blocks
uniform sampler2D HeatGrid;

layout(location = 0) out vec4 fragColor;

// The noise texture's size, which it repeats at (HeatHazeRenderer.NOISE_SIZE)
const float NOISE_SIZE = 60.0;

#include <dsurround:noise.glsl>

const float PI = 3.14159265;
// Cells around the horizon: a whole number of the noise's repeats, so where the angle wraps can't be seen
const float CELLS_AROUND = 180.0;
// Cells a second the shimmer rises
const float RISE = 1.6;
// Nothing nearer than this bends, in blocks; past it the bending grows toward all of it over about FALLOFF more
const float NEAR = 1.5;
const float FALLOFF = 24.0;
// How far the sky is, which has no distance
const float FAR_AWAY = 1.0e4;
// A point on a pixel's line of sight far off, for its direction (as the ground fog's): not one near the camera, which
// view bobbing moves a few hundredths of a block in the projection
const float DIRECTION_DEPTH = 1.0e-5;
// A bent read landing on something nearer than this share of the pixel's own distance is an edge: not taken
const float EDGE = 0.85;
// Reads along the line of sight through the hot air over the surfaces
const int SURFACE_STEPS = 16;
// Blocks of the hottest air for the bending to reach most of all of it
const float SURFACE_PATH = 6.0;
// Over a hot surface it bends more than the dimension's air at most: a patch of lava needs more to be seen than air
// wavering everywhere (seen in game on 1.12.2, 2026-12-08: lava looked right at 100% strength where the Nether did at
// 40%)
const float SURFACE_BOOST = 3.75;

float depth_to_ndc(float depth) {
    return DepthZeroToOne > 0.5 ? depth : depth * 2.0 - 1.0;
}

// A point on the screen and its depth, back into a place relative to the camera
vec3 unproject(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth_to_ndc(depth), 1.0);
    return p.xyz / p.w;
}

// How far a pixel's line of sight goes, from the camera to what it shows
float distance_to(vec2 uv, float depth) {
    if (depth <= 0.0) {
        return FAR_AWAY;
    }
    return length(unproject(uv, depth));
}

// How hot the air is at a point (relative to the camera): the column's heat, all of it from the bottom of its hot air
// up to its surface, thinning to nothing Layer blocks over the surface and a little under the bottom, and toward the
// grid's edge
float hot_air(vec3 p) {
    vec3 cell = texture(HeatGrid, (p.xz - GridCorner) / GridSize).rgb;
    float above = p.y - (GridBase + cell.g * HeightRange);
    float layer = clamp(1.0 - above / Layer, 0.0, 1.0);
    float under = clamp((p.y - (GridBase + cell.b * HeightRange)) / 0.3 + 1.0, 0.0, 1.0);
    float edge = 1.0 - smoothstep(GridRadius * 0.7, GridRadius, length(p.xz));
    return cell.r * layer * layer * under * edge;
}

// How much the hot air over the surfaces bends a line of sight from the camera, dist blocks long: the part of it in the
// heights the air lies between and within the grid, marched
float surface_amount(vec3 dir, float dist) {
    float t0 = 0.0;
    float t1 = min(dist, GridRadius * 1.5);
    if (abs(dir.y) > 1.0e-4) {
        float a = SlabBottom / dir.y;
        float b = SlabTop / dir.y;
        t0 = max(t0, min(a, b));
        t1 = min(t1, max(a, b));
    } else if (SlabBottom > 0.0 || SlabTop < 0.0) {
        return 0.0;
    }
    if (t1 <= t0) {
        return 0.0;
    }
    float step = (t1 - t0) / float(SURFACE_STEPS);
    float sum = 0.0;
    for (int k = 0; k < SURFACE_STEPS; k++) {
        sum += hot_air(dir * (t0 + (float(k) + 0.5) * step));
    }
    return 1.0 - exp(-sum * step / SURFACE_PATH);
}

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    float depth = texture(DepthSampler, uv).r;
    vec3 dir = normalize(unproject(uv, DIRECTION_DEPTH));
    float dist = distance_to(uv, depth);

    // Everywhere: looking steeply up or down, through less of the layer of hot air
    float amount = DimStrength * (1.0 - exp(-max(dist - NEAR, 0.0) / FALLOFF)) * (1.0 - 0.6 * abs(dir.y));
    if (HasSurfaces > 0.5) {
        amount = max(amount, surface_amount(dir, dist) * SURFACE_BOOST);
    }
    // Less than a twentieth of a pixel: the scene is already there
    if (amount * Amplitude * ScreenSize.y < 0.05) {
        discard;
    }

    vec2 p = vec2(atan(dir.z, dir.x) / (2.0 * PI), asin(clamp(dir.y, -1.0, 1.0)) / PI * 0.5) * CELLS_AROUND;
    vec2 broad = noise2(p + vec2(0.0, -Seconds * RISE)) - 0.5;
    vec2 fine = noise2(p * 2.0 + vec2(Seconds * 0.4 + 17.0, -Seconds * RISE * 2.3)) - 0.5;
    vec2 n = broad * 1.3 + fine * 0.7;
    // Mostly up and down, as hot air rises; the sideways part a share of the screen's height too
    vec2 offset = vec2(n.x * 0.5 * ScreenSize.y / ScreenSize.x, n.y) * Amplitude * amount;

    vec2 bent = clamp(uv + offset, 0.5 / ScreenSize, 1.0 - 0.5 / ScreenSize);
    float bentDepth = texture(DepthSampler, bent).r;
    // Nearer is a greater depth
    if (bentDepth > depth && distance_to(bent, bentDepth) < dist * EDGE) {
        bent = uv;
    }
    fragColor = vec4(texture(SceneSampler, bent).rgb, 1.0);
}
