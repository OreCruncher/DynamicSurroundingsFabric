// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StormSkyTests {

    private static final float DELTA = 1.0e-6F;

    @Test
    void aFullStormDarkensAsTheWorldsThunder() {
        assertEquals(0.8F, StormSky.thunderLevel(0.8F, 1F, 1F), DELTA);
    }

    @Test
    void aThunderstormAtHalfStrengthDarkensAsHalfOne() {
        assertEquals(0.5F, StormSky.thunderLevel(1F, 1F, 0.5F), DELTA);
    }

    @Test
    void theThundersShareOfTheRainIsKept() {
        // The world's thunder is its share times the rain level: 0.6 of a rain at 0.5
        assertEquals(0.6F * 0.25F, StormSky.thunderLevel(0.3F, 0.5F, 0.25F), DELTA);
    }

    @Test
    void noThunderOrNoRainGivesNoThunder() {
        assertEquals(0F, StormSky.thunderLevel(0F, 1F, 0.5F));
        assertEquals(0F, StormSky.thunderLevel(0.5F, 0F, 0F));
        assertEquals(0F, StormSky.thunderLevel(Float.NaN, 1F, 0.5F));
    }

    @Test
    void neverMoreThanTheWorldsThunder() {
        // A storm level over the world's (none should be) still gives no more than the world's thunder
        assertEquals(0.4F, StormSky.thunderLevel(0.4F, 0.5F, 0.9F), DELTA);
    }
}
