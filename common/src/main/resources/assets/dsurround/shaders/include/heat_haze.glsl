// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

// The heat haze's values (HeatHazeFrame, packed by HeatHazeRenderer): the matrix, then four vec4s.

layout(std140) uniform HeatHazeInfo {
    // From the screen to positions relative to the camera, as the world was drawn (view bobbing and all)
    mat4 InvViewProj;
    // The screen's size in pixels
    vec2 ScreenSize;
    // Seconds of the haze's own clock
    float Seconds;
    // The most a pixel is read from away, as a share of the screen's height: the option's strength in it
    float Amplitude;
    // How strong the haze everywhere is (the dimension's, the hot biomes'), 0 to 1
    float DimStrength;
    // 1 if there are hot surfaces around the camera, 0 if not
    float HasSurfaces;
    // How high over a surface its hot air reaches, in blocks
    float Layer;
    // The heights a grid texel holds, from the grid's base up, in blocks
    float HeightRange;
    // The grid's first column, relative to the camera
    vec2 GridCorner;
    // Columns along a side of the grid, and how far from its middle it reaches
    float GridSize;
    float GridRadius;
    // The grid's base, and the heights the hot air lies between, relative to the camera
    float GridBase;
    float SlabBottom;
    float SlabTop;
    // 1 if clip space depth runs 0 to 1, 0 if it runs -1 to 1
    float DepthZeroToOne;
};
