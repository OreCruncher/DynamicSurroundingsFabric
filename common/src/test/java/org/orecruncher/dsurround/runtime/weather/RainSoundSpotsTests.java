// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.lib.random.Randomizer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests where a rain sound plays: mostly near the player, on what the rain lands on, in the open or above as vanilla
 * decides it, and vanilla's volume and pitch for each, scaled as the sound handed in was.
 */
public class RainSoundSpotsTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final float EPSILON = 1.0E-5F;
    private static final BlockPos CAMERA = new BlockPos(100, 64, -40);

    /**
     * Flat ground: the heightmap at 64 everywhere, so the rain lands on blocks at 63, and it rains everywhere
     */
    private static RainSoundSpots.Columns flat(int heightmapY) {
        return columns((x, z) -> heightmapY, true);
    }

    private interface Height {
        int at(int x, int z);
    }

    private static RainSoundSpots.Columns columns(Height height, boolean rains) {
        return new RainSoundSpots.Columns() {
            @Override
            public int heightmapY(int x, int z) {
                return height.at(x, z);
            }

            @Override
            public boolean rains(int x, int y, int z) {
                return rains;
            }

            @Override
            public int minY() {
                return -64;
            }
        };
    }

    private static double shareWithin(double blocks, int radius) {
        var random = Randomizer.create(3);
        int n = 200000;
        int within = 0;
        for (int i = 0; i < n; i++)
            if (RainSoundSpots.distance(random.nextDouble(), radius) < blocks)
                within++;
        return (double) within / n;
    }

    @Test
    void mostSoundsPlayNearThePlayer() {
        assertEquals(0.45, shareWithin(2, 10), 0.01);
        assertEquals(0.50, shareWithin(2.5, 10), 0.01);
        assertEquals(0.63, shareWithin(4, 10), 0.01);
        assertEquals(0.77, shareWithin(6, 10), 0.01);
    }

    @Test
    void soundsReachOutToTheRadius() {
        assertEquals(0D, RainSoundSpots.distance(0D, 10));
        assertEquals(10D, RainSoundSpots.distance(1D, 10));
        assertEquals(1D, shareWithin(10.0001, 10));
    }

    @Test
    void aSpotIsOnTheBlockTheRainLandsOnWithinTheRadius() {
        var random = Randomizer.create(7);
        var columns = flat(64);
        for (int i = 0; i < 10000; i++) {
            var spot = RainSoundSpots.find(columns, CAMERA, 10, random);
            assertNotNull(spot);
            assertEquals(63, spot.landing().getY());
            double dx = spot.landing().getX() + 0.5D - (CAMERA.getX() + 0.5D);
            double dz = spot.landing().getZ() + 0.5D - (CAMERA.getZ() + 0.5D);
            assertTrue(Math.sqrt(dx * dx + dz * dz) <= 10D + Math.sqrt(0.5D), "too far: " + spot);
            assertFalse(spot.above());
        }
    }

    @Test
    void noSpotWhereItDoesntRainOrTheRainLandsOutOfReach() {
        var random = Randomizer.create(11);
        assertNull(RainSoundSpots.find(columns((x, z) -> 64, false), CAMERA, 10, random));
        assertNull(RainSoundSpots.find(flat(CAMERA.getY() + RainSoundSpots.REACH_Y + 1), CAMERA, 10, random));
        assertNull(RainSoundSpots.find(flat(CAMERA.getY() - RainSoundSpots.REACH_Y - 1), CAMERA, 10, random));
        assertNull(RainSoundSpots.find(flat(-64), new BlockPos(0, -60, 0), 10, random));
    }

    @Test
    void underARoofTheRainOnItIsHeardAbove() {
        // A roof over everything at 70: the rain lands on its blocks at 69, over the camera's head
        var spot = RainSoundSpots.find(flat(70), CAMERA, 10, Randomizer.create(5));
        assertNotNull(spot);
        assertTrue(spot.above());
        // Only a block over the camera: in the open, as vanilla has it
        assertFalse(RainSoundSpots.isAbove(flat(66), CAMERA, 65));
        // Rain landing high on a cliff, with the camera in the open: in the open
        var cliff = columns((x, z) -> x == CAMERA.getX() && z == CAMERA.getZ() ? 64 : 70, true);
        assertFalse(RainSoundSpots.isAbove(cliff, CAMERA, 69));
    }

    @Test
    void aMovedSoundKeepsVanillasVolumeAndPitchForWhereItIs() {
        // Unchanged where it stays in the open or above
        assertEquals(0.2F, RainSoundSpots.volume(false, false, 0.2F), EPSILON);
        assertEquals(0.1F, RainSoundSpots.volume(true, true, 0.1F), EPSILON);
        // Moved from above into the open, and back
        assertEquals(RainSoundSpots.OPEN_VOLUME, RainSoundSpots.volume(false, true, RainSoundSpots.ABOVE_VOLUME), EPSILON);
        assertEquals(RainSoundSpots.ABOVE_PITCH, RainSoundSpots.pitch(true, false, RainSoundSpots.OPEN_PITCH), EPSILON);
        // A seasons mod's lighter rain, at half volume, stays at half
        assertEquals(RainSoundSpots.ABOVE_VOLUME * 0.5F, RainSoundSpots.volume(true, false, RainSoundSpots.OPEN_VOLUME * 0.5F), EPSILON);
    }
}
