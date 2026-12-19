// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * When the scene's depth is copied for soft particles: while any are about, and a little after
 */
public class DepthDemandTests {

    private static final long TICK = 50_000_000L;

    @Test
    void notWantedUntilAsked() {
        // Whatever the clock says: System.nanoTime can start anywhere, below zero too
        for (long now : new long[]{0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE})
            assertFalse(new DepthDemand().isWanted(now));
    }

    @Test
    void wantedThroughTheFramesBetweenTicks() {
        var demand = new DepthDemand();
        for (int tick = 0; tick < 40; tick++) {
            demand.ask();
            for (int frame = 0; frame < 10; frame++)
                assertTrue(demand.isWanted(tick * TICK + frame * TICK / 10));
        }
    }

    @Test
    void droppedOnceTheyAreGone() {
        var demand = new DepthDemand();
        demand.ask();
        assertTrue(demand.isWanted(1000L));
        assertTrue(demand.isWanted(1000L + DepthDemand.KEEP_NANOS - 1));
        assertFalse(demand.isWanted(1000L + DepthDemand.KEEP_NANOS));
        // And again when more come
        demand.ask();
        assertTrue(demand.isWanted(1000L + 10 * DepthDemand.KEEP_NANOS));
    }

    @Test
    void theClockMayWrap() {
        var demand = new DepthDemand();
        demand.ask();
        assertTrue(demand.isWanted(Long.MAX_VALUE - 10));
        assertTrue(demand.isWanted(Long.MIN_VALUE + 10));
    }
}
