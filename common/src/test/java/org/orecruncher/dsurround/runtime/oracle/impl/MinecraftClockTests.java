// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.oracle.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The time of day a dimension's sunAngle stands for, as the clock shows it
 */
class MinecraftClockTests {

    @Test
    void theSunAngleGivesTheGamesTimeOfDay() {
        // The game's day: 0 sunrise, 6000 noon, 12000 sunset, 18000 midnight
        assertEquals(6000L, MinecraftClock.timeOfDay(0F));
        assertEquals(12000L, MinecraftClock.timeOfDay(90F));
        assertEquals(18000L, MinecraftClock.timeOfDay(180F));
        assertEquals(0L, MinecraftClock.timeOfDay(270F));
        assertEquals(6000L, MinecraftClock.timeOfDay(360F));
        assertEquals(0L, MinecraftClock.timeOfDay(-90F));
    }
}
