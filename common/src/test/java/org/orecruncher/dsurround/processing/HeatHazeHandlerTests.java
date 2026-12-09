// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for how the heat haze handler averages the biomes' haze around the player
 */
public class HeatHazeHandlerTests {

    private static final float EPSILON = 1.0e-5F;

    /**
     * Each block column's value, averaged one at a time: what the cells' average stands for
     */
    private static float byColumns(int x, int z, int range, HeatHazeHandler.CellValue cells) {
        float sum = 0F;
        for (int dz = -range; dz <= range; dz++)
            for (int dx = -range; dx <= range; dx++)
                sum += cells.at((x + dx) >> 2, (z + dz) >> 2);
        int side = 2 * range + 1;
        return sum / (side * side);
    }

    @Test
    void aBiomeEverywhereIsItsOwnHaze() {
        assertEquals(0.4F, HeatHazeHandler.averageOverColumns(13, -7, HeatHazeHandler.BIOME_RANGE, (qx, qz) -> 0.4F), EPSILON);
    }

    @Test
    void theAverageIsEachColumnsCountedOnce() {
        // A desert east of x 8 and plains west of it, the player in either and on the edge; and a patchwork
        HeatHazeHandler.CellValue edge = (qx, qz) -> qx >= 2 ? 1F : 0F;
        HeatHazeHandler.CellValue patches = (qx, qz) -> ((qx * 31 + qz * 17) & 3) / 3F;
        for (int x : new int[]{-30, -3, 0, 7, 8, 9, 25, 41})
            for (int z : new int[]{-17, 0, 5}) {
                assertEquals(byColumns(x, z, HeatHazeHandler.BIOME_RANGE, edge),
                        HeatHazeHandler.averageOverColumns(x, z, HeatHazeHandler.BIOME_RANGE, edge), EPSILON, x + ", " + z);
                assertEquals(byColumns(x, z, HeatHazeHandler.BIOME_RANGE, patches),
                        HeatHazeHandler.averageOverColumns(x, z, HeatHazeHandler.BIOME_RANGE, patches), EPSILON, x + ", " + z);
            }
    }

    @Test
    void itFadesInAcrossABiomesEdge() {
        // Walking east into a desert that starts at x 8: none far west of it, half on its edge, all far into it
        HeatHazeHandler.CellValue desert = (qx, qz) -> qx >= 2 ? 1F : 0F;
        int range = HeatHazeHandler.BIOME_RANGE;
        assertEquals(0F, HeatHazeHandler.averageOverColumns(8 - range - 1, 0, range, desert), EPSILON);
        assertEquals(1F, HeatHazeHandler.averageOverColumns(8 + range, 0, range, desert), EPSILON);
        float last = -1F;
        for (int x = 8 - range; x <= 8 + range; x++) {
            float haze = HeatHazeHandler.averageOverColumns(x, 0, range, desert);
            assertEquals(true, haze > last, "rises at " + x);
            last = haze;
        }
    }
}
