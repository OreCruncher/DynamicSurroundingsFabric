// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing.fog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for how the biome fog shades its color (the averaging is {@code BiomeCellsTests}').
 */
public class BiomeFogRangeCalculatorTests {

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
}
