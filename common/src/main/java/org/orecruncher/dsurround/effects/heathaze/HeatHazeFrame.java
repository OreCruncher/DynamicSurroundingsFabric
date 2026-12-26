// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.heathaze;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.orecruncher.dsurround.effects.FrameBlock;

import static org.orecruncher.dsurround.effects.FrameBlock.put;

/**
 * The heat haze's values for a frame ({@code HeatHazeInfo}, shaders/include/heat_haze.glsl), worked out with no GPU in
 * sight: {@link HeatHazeRenderer} only packs them into its uniform block. Positions are relative to the camera.
 *
 * @param invViewProj turns a pixel's place on the screen and its depth back into a place, from the camera
 * @param vec4s       the rest, four floats to a vector
 */
public record HeatHazeFrame(Matrix4fc invViewProj, float[] vec4s) implements FrameBlock.Frame {

    /**
     * Vectors after the matrix
     */
    public static final int VECTORS = 4;

    // Where some of the values are, as indexes into vec4s, for tests
    static final int AMPLITUDE = 3;
    static final int HAS_SURFACES = 5;
    static final int GRID_CORNER = 8;
    static final int SLAB = 13;

    /**
     * @param field      the hot surfaces around the camera, or null where there are none
     * @param camX       where the camera is, in the world
     * @param gridBaseY  the height the grid's texels' heights are above (see {@link HeatGrid#baseY})
     * @param projection the frame's projection, view bobbing in it (see {@code LevelProjection})
     * @param modelView  the camera's rotation
     * @param width      the size in pixels of the scene
     * @param seconds    a running time, for the shimmer to rise
     * @param amplitude  the furthest a pixel is read from away, as a share of the screen's height, the option's
     *                   strength in it
     * @param strength   how strong the haze is everywhere, 0 to 1
     * @param zeroToOne  whether the device's depth runs 0 to 1 (rather than -1 to 1)
     */
    public static HeatHazeFrame of(@Nullable HeatField field, double camX, double camY, double camZ, int gridBaseY,
                                   Matrix4fc projection, Matrix4fc modelView, int width, int height, float seconds,
                                   float amplitude, float strength, boolean zeroToOne) {
        var invViewProj = new Matrix4f(projection).mul(modelView).invert();
        var v = new float[VECTORS * 4];
        boolean surfaces = field != null && !field.isEmpty();
        put(v, 0, width, height, seconds, amplitude);
        put(v, 1, strength, surfaces ? 1F : 0F, HeatGrid.LAYER, HeatGrid.HEIGHT_RANGE);
        if (surfaces) {
            put(v, 2, (float) (field.originX() - camX), (float) (field.originZ() - camZ), field.size(), field.radius());
            // The layer of hot air the line of sight is marched through: from the lowest bottom (a lavafall's foot) to
            // the top of the air over the highest surface
            put(v, 3, (float) (gridBaseY - camY), (float) (field.lowest() - camY),
                    (float) (field.highest() + HeatGrid.LAYER - camY), zeroToOne ? 1F : 0F);
        } else {
            put(v, 2, 0F, 0F, 1F, 1F);
            put(v, 3, 0F, 0F, 0F, zeroToOne ? 1F : 0F);
        }
        return new HeatHazeFrame(invViewProj, v);
    }
}
