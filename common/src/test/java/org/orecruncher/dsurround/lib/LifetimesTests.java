// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What {@link Lifetimes} lets go of, and when. The registrations are static, as the game's are: each test names its
 * own and looks only at those.
 */
public class LifetimesTests {

    @Test
    void aLevelsCacheGoesWithTheLevel() {
        Lifetimes.Scoped<Map<String, String>> cache = Lifetimes.perWorld("test: level cache", HashMap::new);
        var first = cache.get();
        first.put("a", "b");
        assertSame(first, cache.get(), "kept while the level lasts");
        assertEquals(1, Lifetimes.sizes().get("test: level cache"));
        Lifetimes.worldEnded();
        assertEquals(0, Lifetimes.sizes().get("test: level cache"), "let go, and not made again until asked for");
        assertNotSame(first, cache.get());
        assertTrue(cache.get().isEmpty());
    }

    @Test
    void aSessionsCacheOutlivesItsLevels() {
        Lifetimes.Scoped<List<String>> cache = Lifetimes.perSession("test: session cache", ArrayList::new);
        cache.get().add("kept");
        Lifetimes.worldEnded();
        assertEquals(1, cache.get().size(), "a dimension change keeps it");
        Lifetimes.sessionEnded();
        assertTrue(cache.get().isEmpty(), "leaving lets it go");
    }

    @Test
    void oneFailingDoesntKeepTheRest() {
        var ran = new AtomicInteger();
        Lifetimes.onWorldEnd(() -> {
            throw new IllegalStateException("planted");
        });
        Lifetimes.onWorldEnd(ran::incrementAndGet);
        Lifetimes.worldEnded();
        assertEquals(1, ran.get());
    }

    @Test
    void aCountThatCantBeReadIsMinusOne() {
        Lifetimes.watch("test: unreadable", () -> {
            throw new IllegalStateException("planted");
        });
        Lifetimes.watch("test: readable", () -> 7);
        assertEquals(-1, Lifetimes.sizes().get("test: unreadable"));
        assertEquals(7, Lifetimes.sizes().get("test: readable"));
    }
}
