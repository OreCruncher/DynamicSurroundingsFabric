// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class RingRebuildTests {

    private static List<List<Integer>> run(int distance) {
        var rebuild = new RingRebuild(distance);
        var byTick = new ArrayList<List<Integer>>();
        boolean more = true;
        while (more) {
            var marked = new ArrayList<Integer>();
            more = rebuild.tick(marked::add);
            byTick.add(marked);
            assertTrue(byTick.size() <= RingRebuild.SPREAD_TICKS + 1, "runs past its spread");
        }
        return byTick;
    }

    @Test
    void everyRingIsMarkedOnceNearestFirst() {
        var marked = run(17).stream().flatMap(List::stream).toList();
        assertEquals(IntStream.rangeClosed(0, 17).boxed().toList(), marked);
    }

    @Test
    void theCameraColumnAtOnceAndTheLastRingAtTheEndOfTheSpread() {
        var byTick = run(17);
        assertEquals(List.of(0), byTick.getFirst());
        assertEquals(RingRebuild.SPREAD_TICKS + 1, byTick.size());
        assertEquals(List.of(17), byTick.getLast());
    }

    @Test
    void manyRingsATickAtAFarDistance() {
        // More rings than ticks: they come several a tick, still all marked within the spread
        var byTick = run(RingRebuild.SPREAD_TICKS * 3);
        assertEquals(RingRebuild.SPREAD_TICKS * 3 + 1, byTick.stream().mapToInt(List::size).sum());
        assertEquals(RingRebuild.SPREAD_TICKS + 1, byTick.size());
    }

    @Test
    void aDistanceOfNothingIsTheOneColumn() {
        assertEquals(List.of(List.of(0)), run(0));
    }
}
