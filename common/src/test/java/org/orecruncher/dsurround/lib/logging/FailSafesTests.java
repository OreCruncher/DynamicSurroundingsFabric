// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.effects.RenderFailSafe;
import org.orecruncher.dsurround.lib.function.Guard;
import org.orecruncher.dsurround.lib.threading.RecordingLog;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What the fail-safes record for {@code /dsconflicts}: a drawing turned off until it is reset, and the errors throttled
 * logs let through.
 */
public class FailSafesTests {

    @BeforeEach
    @AfterEach
    void clear() {
        FailSafes.clear();
    }

    private static Runnable failing() {
        return () -> {
            throw new IllegalStateException("broken");
        };
    }

    @Test
    void aDrawingTurnedOffIsListedUntilItIsReset() {
        var log = new RecordingLog();
        var aurora = new RenderFailSafe("the aurora", log);
        // Another of the same name (each ModShader of an effect has its own)
        var other = new RenderFailSafe("the aurora", log);
        aurora.run(failing(), () -> {
        });
        other.run(failing(), () -> {
        });
        assertEquals(List.of("Drawing the aurora failed; it is turned off until resources are reloaded",
                "Drawing the aurora failed; it is turned off until resources are reloaded"), FailSafes.turnedOff());
        assertEquals(log.entries.getFirst().message(), FailSafes.turnedOff().getFirst());
        // Each is taken out by its own reset, whatever its name
        aurora.reset();
        assertEquals(1, FailSafes.turnedOff().size());
        other.reset();
        assertTrue(FailSafes.turnedOff().isEmpty());
        // A reset with nothing failed changes nothing
        aurora.reset();
        assertTrue(FailSafes.turnedOff().isEmpty());
    }

    @Test
    void errorsAThrottleLogsAreRecordedOnceAndWarningsAreNot() {
        var throttle = LogThrottle.<String>oncePerKey(new RecordingLog(), "rule failures", "the next reload");
        throttle.error("a", new RuntimeException(), "Unable to apply rule [%s]", "a");
        throttle.error("a", new RuntimeException(), "Unable to apply rule [%s]", "a");
        throttle.error("b", new RuntimeException(), () -> "Unable to apply rule [b]");
        throttle.warn("c", "Missing sound %s", "c");
        assertEquals(List.of("Unable to apply rule [a]", "Unable to apply rule [b]"), FailSafes.logged());
        assertTrue(FailSafes.turnedOff().isEmpty());
    }

    @Test
    void aGuardsFailureIsRecordedOnce() {
        var guard = Guard.named("Fog color tint", new RecordingLog());
        guard.run(failing());
        guard.run(failing());
        assertEquals(List.of("Fog color tint failed; the game carries on without it"), FailSafes.logged());
    }

    @Test
    void pastTheLimitErrorsAreOnlyCounted() {
        for (int i = 0; i < FailSafes.LOGGED_LIMIT + 3; i++)
            FailSafes.logged("error " + i);
        FailSafes.logged("error 0");
        assertEquals(FailSafes.LOGGED_LIMIT, FailSafes.logged().size());
        assertEquals(3, FailSafes.moreLogged());
    }

    @Test
    void aMessageIsItsFirstLineShortened() {
        assertEquals("first", FailSafes.shortened("first\nsecond"));
        var longer = FailSafes.shortened("x".repeat(500));
        assertEquals(200, longer.length());
        assertTrue(longer.endsWith("..."));
    }
}
