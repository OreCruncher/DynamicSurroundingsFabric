// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.testing;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ShrinkingTests {

    @Test
    void textShrinksToTheSmallestFailingInput() {
        assertEquals("AB", Shrinking.text("xxAyyBzz-AB-qq", s -> s.contains("AB")).value());
        assertEquals("", Shrinking.text("anything", s -> true).value());
        assertEquals("q", Shrinking.text("abcqdef", s -> s.contains("q")).value());
    }

    @Test
    void finishedShrinkingHasNoNote() {
        var shrunk = Shrinking.text("xxAyyBzz-AB-qq", s -> s.contains("AB"));
        assertFalse(shrunk.timedOut());
        assertEquals("", shrunk.note());
    }

    @Test
    void pastTheLimitShrinkingStopsWithWhatItHas() {
        // A failure that never goes away, however small: without a limit this would be asked about every candidate
        var asked = new AtomicInteger();
        var input = "x".repeat(10_000);
        var shrunk = Shrinking.text(input, s -> asked.incrementAndGet() > 0, Duration.ZERO);
        assertTrue(shrunk.timedOut());
        assertTrue(shrunk.note().contains("may not be minimal"), shrunk.note());
        assertEquals(input, shrunk.value());
        assertEquals(0, asked.get(), "the check was still asked past the limit");
    }

    @Test
    void jsonShrinksToWhatMatters() {
        var entry = JsonParser.parseString("{\"a\": 1, \"b\": [1, 2, {\"bad\": true}], \"c\": \"x\"}");
        var shrunk = ConfigFuzz.shrink(entry, e -> ConfigFuzz.show(e).contains("bad"));
        assertEquals("{\"b\":[{\"bad\":true}]}", ConfigFuzz.show(shrunk.value()));
        assertFalse(shrunk.timedOut());
    }
}
