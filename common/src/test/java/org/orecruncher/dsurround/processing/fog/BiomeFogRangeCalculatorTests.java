// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing.fog;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for how the biome fog averages the biomes around the player.
 */
public class BiomeFogRangeCalculatorTests {

    // A different value in each biome cell
    private static float cellValue(int qx, int qy, int qz) {
        int h = qx * 73856093 ^ qy * 19349663 ^ qz * 83492791;
        return (h & 0xFFFF) / 65535F;
    }

    // What sampling every block did: each block's cell's value, averaged
    private static float everyBlock(BlockPos pos, int range) {
        float sum = 0F;
        int count = 0;
        for (int y = pos.getY() - range; y <= pos.getY() + range; y++)
            for (int z = pos.getZ() - range; z <= pos.getZ() + range; z++)
                for (int x = pos.getX() - range; x <= pos.getX() + range; x++) {
                    sum += cellValue(x >> 2, y >> 2, z >> 2);
                    count++;
                }
        return sum / count;
    }

    @Test
    void theSameAsAveragingEveryBlock() {
        // Regression: every block's biome was read each time the player moved a block, thousands, a few percent of
        // the render thread. Each cell is now read once, counted by its blocks
        int[][] places = {{0, 64, 0}, {1, 70, -1}, {-7, -30, 13}, {2, 63, 3}, {-1000, 200, 3333}};
        for (var p : places) {
            var pos = new BlockPos(p[0], p[1], p[2]);
            for (int range : new int[]{0, 1, 3, 6}) {
                int[] reads = {0};
                float average = BiomeFogRangeCalculator.averageOverCells(pos, range, (qx, qy, qz) -> {
                    reads[0]++;
                    return cellValue(qx, qy, qz);
                });
                assertEquals(everyBlock(pos, range), average, 1e-5F, pos + " within " + range);
                assertTrue(reads[0] <= 64, reads[0] + " reads");
            }
        }
    }

    @Test
    void oneBiomeEverywhereIsItsValue() {
        assertEquals(0.4F, BiomeFogRangeCalculator.averageOverCells(new BlockPos(5, 64, -9), 6, (qx, qy, qz) -> 0.4F), 1e-6F);
    }

    @Test
    void underTheBrightestFogTheBiomesColorShowsAsItIs() {
        // The game's daytime fog, #C0D8FF, at its brightest: the swamp's green replaces it whole
        float[] rgb = {0xC0 / 255F, 0xD8 / 255F, 1F};
        BiomeFogRangeCalculator.shade(rgb, 0x40 / 255F, 0x60 / 255F, 0x40 / 255F, 1F);
        assertArrayEquals(new float[]{0x40 / 255F, 0x60 / 255F, 0x40 / 255F}, rgb, 1e-6F);
    }

    @Test
    void atNightTheBiomesColorIsAsDarkAsTheFog() {
        float[] rgb = {0.05F, 0.06F, 0.1F};
        BiomeFogRangeCalculator.shade(rgb, 1F, 0.5F, 0.25F, 1F);
        assertArrayEquals(new float[]{0.1F, 0.05F, 0.025F}, rgb, 1e-6F);
    }

    @Test
    void theColorShowsAsFarAsItsShareOfTheArea() {
        float[] rgb = {0.8F, 0.8F, 1F};
        BiomeFogRangeCalculator.shade(rgb, 0F, 1F, 0F, 0.25F);
        assertArrayEquals(new float[]{0.6F, 0.85F, 0.75F}, rgb, 1e-6F);
        float[] none = {0.8F, 0.8F, 1F};
        BiomeFogRangeCalculator.shade(none, 0F, 1F, 0F, 0F);
        assertArrayEquals(new float[]{0.8F, 0.8F, 1F}, none);
    }

    @Test
    void everyBlockIsInOneCell() {
        int[] blocks = {0};
        float area = BiomeFogRangeCalculator.forEachCell(new BlockPos(-3, 70, 13), 6, (qx, qy, qz, n) -> blocks[0] += n);
        assertEquals(13 * 13 * 13, area);
        assertEquals(13 * 13 * 13, blocks[0]);
    }
}
