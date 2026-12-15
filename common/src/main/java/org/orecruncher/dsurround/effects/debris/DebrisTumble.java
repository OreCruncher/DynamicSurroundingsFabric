// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.debris;

/**
 * How a piece of debris is turned as it is drawn, as a quaternion (x, y, z, w) for a quad lying in its own x-y plane,
 * its front facing +z (as the game's particle quads are). Nothing of the game in it, nor any maths library: plain
 * floats, so it carries over to other versions as it is.
 * <ul>
 *     <li>Tumbling: turned about its own axis ({@link DebrisMotion#axisYaw}, {@link DebrisMotion#axisPitch}) by its
 *     spin, so it shows its face, then its edge, as a leaf or a twig does in the wind.</li>
 *     <li>Lying flat: face up, turned about the vertical by its spin (a piece floating slowly turns).</li>
 * </ul>
 * Between the two it is eased by its {@link DebrisMotion#flatness}. Particle quads have one side, the other culled, so
 * one that would show its back is turned over to show its front ({@link #turnOverToFace}).
 */
public final class DebrisTumble {

    private static final float HALF_SQRT2 = (float) Math.sqrt(0.5D);

    private DebrisTumble() {
    }

    /**
     * Its turn, into {@code out} as x, y, z, w
     *
     * @param axisYaw   its tumbling axis's heading, in radians from east toward south
     * @param axisPitch its tilt from level, in radians
     * @param spin      how far it has turned, in radians
     * @param flatness  0 tumbling to 1 lying flat
     */
    public static void orientation(float axisYaw, float axisPitch, float spin, float flatness, float[] out) {
        float half = spin * 0.5F;
        float sin = (float) Math.sin(half);
        float cosPitch = (float) Math.cos(axisPitch);
        // Tumbling: about its axis by its spin
        float tx = (float) Math.cos(axisYaw) * cosPitch * sin;
        float ty = (float) Math.sin(axisPitch) * sin;
        float tz = (float) Math.sin(axisYaw) * cosPitch * sin;
        float tw = (float) Math.cos(half);

        // Flat: face up (a quarter turn back about x), then about the vertical by its spin
        float ay = sin;
        float aw = tw;
        float fx = -aw * HALF_SQRT2;
        float fy = ay * HALF_SQRT2;
        float fz = ay * HALF_SQRT2;
        float fw = aw * HALF_SQRT2;

        float t = flatness <= 0F ? 0F : Math.min(1F, flatness);
        // The shorter way between them
        if (tx * fx + ty * fy + tz * fz + tw * fw < 0F) {
            fx = -fx;
            fy = -fy;
            fz = -fz;
            fw = -fw;
        }
        float x = tx + (fx - tx) * t;
        float y = ty + (fy - ty) * t;
        float z = tz + (fz - tz) * t;
        float w = tw + (fw - tw) * t;
        float length = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        if (!(length > 1.0E-6F)) {
            out[0] = out[1] = out[2] = 0F;
            out[3] = 1F;
            return;
        }
        out[0] = x / length;
        out[1] = y / length;
        out[2] = z / length;
        out[3] = w / length;
    }

    /**
     * Turns it over (half a turn about its own up) if its front faces away from the camera, so the side drawn is
     * always seen
     *
     * @param toCameraX the way from it to the camera, east
     */
    public static void turnOverToFace(float[] q, float toCameraX, float toCameraY, float toCameraZ) {
        if (frontX(q) * toCameraX + frontY(q) * toCameraY + frontZ(q) * toCameraZ >= 0F)
            return;
        // q times half a turn about y: (0, 1, 0, 0)
        float x = q[0], y = q[1], z = q[2], w = q[3];
        q[0] = -z;
        q[1] = w;
        q[2] = x;
        q[3] = -y;
    }

    /**
     * The way its front faces: +z turned by it
     */
    public static float frontX(float[] q) {
        return 2F * (q[0] * q[2] + q[3] * q[1]);
    }

    public static float frontY(float[] q) {
        return 2F * (q[1] * q[2] - q[3] * q[0]);
    }

    public static float frontZ(float[] q) {
        return 1F - 2F * (q[0] * q[0] + q[1] * q[1]);
    }
}
