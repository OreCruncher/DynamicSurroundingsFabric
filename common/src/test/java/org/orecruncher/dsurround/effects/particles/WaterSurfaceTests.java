// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for how foam and debris lie on the water: the surface as the game draws it, from its corners, and the rotation
 * that lays them on a sloping surface.
 */
public class WaterSurfaceTests {

    // Heights as the game's fluid renderer counts them: a source's own (8/9), a block of air, a solid one
    private static final float SOURCE = 8F / 9F;
    private static final float OPEN = 0F;
    private static final float SOLID = -1F;

    // ---- Corners of the drawn surface ----------------------------------------------------------------------------

    @Test
    void aCornerIsFullWhereFluidIsAboveABlockBesideIt() {
        assertEquals(1F, WaterSurface.corner(0.5F, 1F, SOLID, Float.NaN));
        assertEquals(1F, WaterSurface.corner(0.5F, 0.3F, 0.3F, 1F), "or across, where a side has some");
    }

    @Test
    void sourcesAndDeepWaterCountTenTimesOver() {
        // A source between two shallow sides: the corner stays near the source's height
        float corner = WaterSurface.corner(SOURCE, 0.2F, 0.2F, 0.2F);
        assertEquals((SOURCE * 10F + 0.2F * 3F) / 13F, corner, 1.0E-6F);
    }

    @Test
    void solidBlocksAreLeftOutAndOpenOnesPullTheCornerDown() {
        assertEquals(0.5F, WaterSurface.corner(0.5F, SOLID, SOLID, Float.NaN), 1.0E-6F, "banks both sides: its own height");
        assertEquals(0.25F, WaterSurface.corner(0.5F, OPEN, SOLID, Float.NaN), 1.0E-6F, "an edge: down toward the bottom");
    }

    @Test
    void theBlockAcrossCountsOnlyWhereASideHasFluid() {
        // Neither side has any: the block across isn't read, so a full one there changes nothing
        assertEquals(0.5F, WaterSurface.corner(0.5F, SOLID, OPEN, 1F) * 2F, 1.0E-6F);
        assertEquals((0.5F + 0.5F + 0.5F) / 3F, WaterSurface.corner(0.5F, 0.5F, SOLID, 0.5F), 1.0E-6F);
    }

    @Test
    void aCascadeSlopesDownAsItIsDrawn() {
        // A one-wide stair of water running south, stone either side. Each step is flowing water (7/9), with the
        // water falling from the step above beside it to the north (full: water over it) and open air to the south,
        // where the water drops to the next step. Drawn, the north edge is full and the south edge halfway down;
        // the old way read stone beside the block and its own height, and came out level
        float flowing = 7F / 9F;
        float north = WaterSurface.corner(flowing, 1F, SOLID, SOLID);
        float south = WaterSurface.corner(flowing, OPEN, SOLID, Float.NaN);
        assertEquals(1F, north);
        assertEquals(flowing / 2F, south, 1.0E-6F);
    }

    // ---- Lying on the drawn quad ---------------------------------------------------------------------------------

    @Test
    void aPatchLiesOnTheQuadBetweenTheCorners() {
        var surface = new WaterSurface.Surface(0D, 0D, 64.8D, 64.6D, 64.4D, 64.2D, 0L);
        assertEquals(64.8D, surface.heightAt(0D, 0D), 1.0E-9);
        assertEquals(64.2D, surface.heightAt(1D, 1D), 1.0E-9);
        assertEquals(64.5D, surface.heightAt(0.5D, 0.5D), 1.0E-9);
        assertEquals(-0.2D, surface.slopeXAt(0.5D), 1.0E-9, "falling east");
        assertEquals(-0.4D, surface.slopeZAt(0.5D), 1.0E-9, "and faster south");
    }

    @Test
    void aTwistedQuadsSlopeChangesAcrossIt() {
        // Only the south-east corner low: the slope east is level along the north edge, steep along the south
        var surface = new WaterSurface.Surface(0D, 0D, 64.8D, 64.8D, 64.8D, 64.0D, 0L);
        assertEquals(0D, surface.slopeXAt(0D), 1.0E-9);
        assertEquals(-0.8D, surface.slopeXAt(1D), 1.0E-9);
    }

    // ---- Orientation ---------------------------------------------------------------------------------------------

    /**
     * The way the quad faces once rotated: its face is +Z before rotating.
     */
    private static Vector3f facing(float slopeX, float slopeZ, float spin) {
        return WaterSurface.orientation(slopeX, slopeZ, spin).transform(new Vector3f(0F, 0F, 1F));
    }

    private static void assertDirection(Vector3f expected, Vector3f actual) {
        assertEquals(expected.x, actual.x, 1.0E-5, "x of " + actual);
        assertEquals(expected.y, actual.y, 1.0E-5, "y of " + actual);
        assertEquals(expected.z, actual.z, 1.0E-5, "z of " + actual);
    }

    @Test
    void levelWaterFacesStraightUpWhateverTheSpin() {
        for (float spin : new float[]{0F, 1F, 2.5F, -0.7F})
            assertDirection(new Vector3f(0F, 1F, 0F), facing(0F, 0F, spin));
    }

    @Test
    void slopingWaterFacesOutOfTheSurfaceWhateverTheSpin() {
        // Falling toward +X (east) by 0.5 per block: the surface faces up and a little east
        var normal = new Vector3f(0.5F, 1F, 0F).normalize();
        for (float spin : new float[]{0F, 1F, 2.5F})
            assertDirection(normal, facing(-0.5F, 0F, spin));

        // Rising toward +Z (south): it faces up and a little north
        assertDirection(new Vector3f(0F, 1F, -0.3F).normalize(), facing(0F, 0.3F, 0F));
    }

    @Test
    void aRotationSetAgainIsTheSameAsANewOne() {
        // Each patch keeps its rotation and sets it again every frame: what it held before mustn't carry over
        var kept = WaterSurface.orientation(0.7F, -0.4F, 2F);
        for (float[] s : new float[][]{{0F, 0F, 0F}, {-0.5F, 0.3F, 1F}, {1.2F, 0F, -2.5F}}) {
            var fresh = WaterSurface.orientation(s[0], s[1], s[2]);
            var reused = WaterSurface.orientation(s[0], s[1], s[2], kept);
            assertSame(kept, reused);
            assertDirection(fresh.transform(new Vector3f(0F, 0F, 1F)), reused.transform(new Vector3f(0F, 0F, 1F)));
            assertDirection(fresh.transform(new Vector3f(1F, 0F, 0F)), reused.transform(new Vector3f(1F, 0F, 0F)));
        }
    }

    /**
     * The angle between where two rotations take the quad's face and its +X edge, the larger, in degrees
     */
    private static double degreesApart(Quaternionf a, Quaternionf b) {
        double worst = 0;
        for (var axis : new Vector3f[]{new Vector3f(0F, 0F, 1F), new Vector3f(1F, 0F, 0F)}) {
            var u = a.transform(new Vector3f(axis));
            var v = b.transform(new Vector3f(axis));
            worst = Math.max(worst, Math.toDegrees(u.angle(v)));
        }
        return worst;
    }

    @Test
    void aBlendBetweenTicksFollowsTheWorkedOutOrientation() {
        // As foam turns in a tick: its spin by up to 0.03 rad, its slope eased 0.3 of the way to the surface's, up to
        // the steepest (tan 60 degrees) from level, the largest turn it makes, landing on a step's edge
        float steepest = (float) Math.tan(Math.toRadians(60D));
        float[][] ticks = {
                // slope x, z before; after; spin before; after
                {0F, 0F, 0.3F * steepest, 0F, 1F, 1.03F},
                {0F, 0F, 0F, -0.3F * steepest, -2F, -2.03F},
                {0.2F, -0.1F, 0.25F, -0.12F, 0.5F, 0.53F},
                {-1F, 0.5F, -1.05F, 0.52F, 3F, 2.97F},
        };
        double worst = 0;
        for (var t : ticks) {
            var from = WaterSurface.orientation(t[0], t[1], t[4]);
            var to = WaterSurface.orientation(t[2], t[3], t[5]);
            for (float partial = 0F; partial <= 1F; partial += 0.125F) {
                var blended = WaterSurface.blend(from, to, partial, new Quaternionf());
                var exact = WaterSurface.orientation(Mth.lerp(partial, t[0], t[2]), Mth.lerp(partial, t[1], t[3]),
                        Mth.lerp(partial, t[4], t[5]));
                worst = Math.max(worst, degreesApart(blended, exact));
            }
        }
        // Most is in the landing tick, the 27 degree tilt (0.84 degrees at most, half way through the tick); neither
        // way between ticks is the true one, and a patch is a third of a block across
        assertTrue(worst < 1D, "blend strays " + worst + " degrees from the worked out orientation");
    }

    @Test
    void aBlendStartsAndEndsOnItsTicks() {
        var from = WaterSurface.orientation(0.2F, -0.4F, 1F);
        var to = WaterSurface.orientation(0.3F, -0.35F, 1.03F);
        assertEquals(0D, degreesApart(from, WaterSurface.blend(from, to, 0F, new Quaternionf())), 1.0E-3);
        assertEquals(0D, degreesApart(to, WaterSurface.blend(from, to, 1F, new Quaternionf())), 1.0E-3);
    }

    @Test
    void aBlendTakesTheShortWayRound() {
        // q and -q are the same rotation: a blend between them stays put rather than swinging the long way round
        var q = WaterSurface.orientation(0.4F, 0.1F, 2F);
        var negated = new Quaternionf(-q.x, -q.y, -q.z, -q.w);
        for (float partial = 0F; partial <= 1F; partial += 0.25F)
            assertEquals(0D, degreesApart(q, WaterSurface.blend(q, negated, partial, new Quaternionf())), 1.0E-3);
    }

    @Test
    void spinTurnsItAboutTheSurfaceNormal() {
        // The quad's edges stay in the surface: its +X edge is perpendicular to the normal, however it is spun
        var normal = new Vector3f(0.5F, 1F, 0F).normalize();
        for (float spin : new float[]{0F, 1F, 2.5F}) {
            var edge = WaterSurface.orientation(-0.5F, 0F, spin).transform(new Vector3f(1F, 0F, 0F));
            assertEquals(0F, edge.dot(normal), 1.0E-5, "edge " + edge + " at spin " + spin);
        }
    }

    @Test
    void aSurfaceIsSharedForAWhileThenWorkedOutAgain() {
        long then = 1000L;
        assertFalse(WaterSurface.isStale(then, then));
        assertFalse(WaterSurface.isStale(then, then + WaterSurface.SURFACE_TICKS - 1));
        assertTrue(WaterSurface.isStale(then, then + WaterSurface.SURFACE_TICKS));
        // The clock went back: nothing from before can be trusted
        assertTrue(WaterSurface.isStale(then, then - 1));
    }

    @Test
    void waterChangesAreFollowedWithinHalfASecond() {
        assertTrue(WaterSurface.SURFACE_TICKS <= 10);
        // And a foam patch's light is read at least every half second too
        assertTrue(WaterFoam.LIGHT_TICKS <= 10, "foam's light");
    }
}
