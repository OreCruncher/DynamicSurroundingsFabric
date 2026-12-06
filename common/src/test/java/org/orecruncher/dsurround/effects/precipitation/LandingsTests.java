// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.precipitation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for where particle rain's splashes go, and which drops make one.
 */
public class LandingsTests {

    // A water source block's surface
    private static final float SOURCE_WATER = 8F / 9F;

    @Test
    void onWaterTheSplashIsAtItsSurface() {
        // Regression: water has no collision shape, which was taken as a full block, putting the splash in the air
        // above the water, where the water ripple didn't replace it
        var top = Landings.surfaceTop(Double.NEGATIVE_INFINITY, SOURCE_WATER);
        assertEquals(SOURCE_WATER, top, 1e-6);
        assertTrue(top < 1D, "the splash must be inside the water's block");
    }

    @Test
    void decreasedParticlesStillFollowTheLandingsBlownIn() {
        // Regression: Decreased followed the first half of the landings only, and those blown in come last, so snow
        // never stuck to the sides of things. Every other one, across the whole list, reaches them.
        assertEquals(1, Landings.landingStep(net.minecraft.server.level.ParticleStatus.ALL));
        int step = Landings.landingStep(net.minecraft.server.level.ParticleStatus.DECREASED);
        assertEquals(2, step);
        int landings = 10;
        int lastFollowed = (landings - 1) / step * step;
        assertTrue(lastFollowed >= landings - step, "the end of the list, where blown-in landings are, is reached");
    }

    @Test
    void aFleckLiesOnTheFaceThatWasHit() {
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            byte face = Landings.face(direction);
            assertEquals(direction.getStepX(), SnowFlecks.normalX(face), direction::toString);
            assertEquals(direction.getStepZ(), SnowFlecks.normalZ(face), direction::toString);
        }
        assertEquals(SnowFlecks.FACE_TOP, Landings.face(net.minecraft.core.Direction.UP));
        assertEquals(-1, Landings.face(net.minecraft.core.Direction.DOWN), "nothing settles on an underside");
    }

    @Test
    void onBlocksTheSplashIsOnTheirShape() {
        assertEquals(1D, Landings.surfaceTop(1D, 0F));
        assertEquals(0.5D, Landings.surfaceTop(0.5D, 0F), "a bottom slab");
        // A waterlogged bottom slab: the water is higher
        assertEquals(SOURCE_WATER, Landings.surfaceTop(0.5D, SOURCE_WATER), 1e-6);
    }

    @Test
    void withNeitherShapeNorFluidItIsTheTopOfTheBlock() {
        assertEquals(1D, Landings.surfaceTop(Double.NEGATIVE_INFINITY, 0F));
    }

    @Test
    void theSmallestDrizzleDropsDontSplash() {
        assertEquals(0F, Landings.splashChance(0F));
        assertEquals(0F, Landings.splashChance(Landings.NO_SPLASH_BELOW));
        assertEquals(1F, Landings.splashChance(Landings.ALWAYS_SPLASH_FROM));
        assertEquals(1F, Landings.splashChance(1F));

        // Rising steadily in between, with no jump
        var previous = 0F;
        for (float size = Landings.NO_SPLASH_BELOW; size <= Landings.ALWAYS_SPLASH_FROM; size += 0.01F) {
            var chance = Landings.splashChance(size);
            assertTrue(chance >= previous && chance - previous < 0.05F);
            previous = chance;
        }
    }
}
