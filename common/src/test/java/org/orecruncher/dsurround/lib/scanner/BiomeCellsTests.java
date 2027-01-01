// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scanner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for averaging the biome cells around a place: the biome fog's cube of blocks, the heat haze's square of columns
 */
public class BiomeCellsTests {

    private static final float EPSILON = 1.0e-5F;
    // The heat haze's: 41 by 41 columns
    private static final int COLUMN_RANGE = 20;

    // A different value in each biome cell
    private static float cellValue(int qx, int qy, int qz) {
        int h = qx * 73856093 ^ qy * 19349663 ^ qz * 83492791;
        return (h & 0xFFFF) / 65535F;
    }

    // What sampling every block did: each block's cell's value, averaged
    private static float everyBlock(int px, int py, int pz, int range) {
        float sum = 0F;
        int count = 0;
        for (int y = py - range; y <= py + range; y++)
            for (int z = pz - range; z <= pz + range; z++)
                for (int x = px - range; x <= px + range; x++) {
                    sum += cellValue(x >> 2, y >> 2, z >> 2);
                    count++;
                }
        return sum / count;
    }

    /**
     * Each block column's value, averaged one at a time: what the cells' average stands for
     */
    private static float byColumns(int x, int z, int range, BiomeCells.ColumnValue cells) {
        float sum = 0F;
        for (int dz = -range; dz <= range; dz++)
            for (int dx = -range; dx <= range; dx++)
                sum += cells.at((x + dx) >> 2, (z + dz) >> 2);
        int side = 2 * range + 1;
        return sum / (side * side);
    }

    @Test
    void theSameAsAveragingEveryBlock() {
        // Regression: every block's biome was read each time the player moved a block, thousands, a few percent of
        // the render thread. Each cell is now read once, counted by its blocks
        int[][] places = {{0, 64, 0}, {1, 70, -1}, {-7, -30, 13}, {2, 63, 3}, {-1000, 200, 3333}};
        for (var p : places) {
            for (int range : new int[]{0, 1, 3, 6}) {
                int[] reads = {0};
                float average = BiomeCells.averageOverCells(p[0], p[1], p[2], range, (qx, qy, qz) -> {
                    reads[0]++;
                    return cellValue(qx, qy, qz);
                });
                assertEquals(everyBlock(p[0], p[1], p[2], range), average, EPSILON, p[0] + "," + p[1] + "," + p[2] + " within " + range);
                assertTrue(reads[0] <= 64, reads[0] + " reads");
            }
        }
    }

    @Test
    void oneBiomeEverywhereIsItsValue() {
        assertEquals(0.4F, BiomeCells.averageOverCells(5, 64, -9, 6, (qx, qy, qz) -> 0.4F), 1e-6F);
        assertEquals(0.4F, BiomeCells.averageOverColumns(13, -7, COLUMN_RANGE, (qx, qz) -> 0.4F), EPSILON);
    }

    @Test
    void everyBlockIsInOneCell() {
        int[] blocks = {0};
        float area = BiomeCells.forEachCell(-3, 70, 13, 6, (qx, qy, qz, n) -> blocks[0] += n);
        assertEquals(13 * 13 * 13, area);
        assertEquals(13 * 13 * 13, blocks[0]);
    }

    @Test
    void theColumnAverageIsEachColumnCountedOnce() {
        // A desert east of x 8 and plains west of it, the player in either and on the edge; and a patchwork
        BiomeCells.ColumnValue edge = (qx, qz) -> qx >= 2 ? 1F : 0F;
        BiomeCells.ColumnValue patches = (qx, qz) -> ((qx * 31 + qz * 17) & 3) / 3F;
        for (int x : new int[]{-30, -3, 0, 7, 8, 9, 25, 41})
            for (int z : new int[]{-17, 0, 5}) {
                assertEquals(byColumns(x, z, COLUMN_RANGE, edge),
                        BiomeCells.averageOverColumns(x, z, COLUMN_RANGE, edge), EPSILON, x + ", " + z);
                assertEquals(byColumns(x, z, COLUMN_RANGE, patches),
                        BiomeCells.averageOverColumns(x, z, COLUMN_RANGE, patches), EPSILON, x + ", " + z);
            }
    }

    @Test
    void itFadesInAcrossABiomesEdge() {
        // Walking east into a desert that starts at x 8: none far west of it, half on its edge, all far into it
        BiomeCells.ColumnValue desert = (qx, qz) -> qx >= 2 ? 1F : 0F;
        int range = COLUMN_RANGE;
        assertEquals(0F, BiomeCells.averageOverColumns(8 - range - 1, 0, range, desert), EPSILON);
        assertEquals(1F, BiomeCells.averageOverColumns(8 + range, 0, range, desert), EPSILON);
        float last = -1F;
        for (int x = 8 - range; x <= 8 + range; x++) {
            float haze = BiomeCells.averageOverColumns(x, 0, range, desert);
            assertTrue(haze > last, "rises at " + x);
            last = haze;
        }
    }
}
