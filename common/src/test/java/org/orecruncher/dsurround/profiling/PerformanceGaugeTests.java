// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the performance overlay's rows and gauge colors.
 */
public class PerformanceGaugeTests {

    private static final double BUDGET = PerformanceWindow.budget(260);
    private static final PerformanceGauge.Labels LABELS = new PerformanceGauge.Labels("Frame", "GPU", "CPU", "Mod");

    // A frame whose GPU and CPU times are measured, without a row each for them, as the older tests expect
    private static List<PerformanceGauge.Row> rows(double frameMs, List<PerformanceGauge.Reading> readings) {
        var rows = new ArrayList<>(PerformanceGauge.rows(LABELS, new PerformanceGauge.Frame(frameMs, 1D, 1D), BUDGET, readings));
        rows.remove(2);
        rows.remove(1);
        return rows;
    }

    @Test
    void theFrameThenTheModThenEachEffect() {
        var rows = rows(14.2D, List.of(
                new PerformanceGauge.Reading("Aurora (cinematic)", 13.9D, 0.3D),
                new PerformanceGauge.Reading("Clouds", 0.1D, 0.2D)));
        assertEquals(List.of("Frame", "Mod", "Aurora (cinematic)", "Clouds"), rows.stream().map(PerformanceGauge.Row::label).toList());
        assertEquals(PerformanceGauge.Scale.FRAME, rows.get(0).scale());
        assertEquals(14.2D / BUDGET, rows.get(0).share(), 1e-9);
        // The mod's: each effect's larger time, added up
        assertEquals(13.9D + 0.2D, rows.get(1).ms(), 1e-9);
        assertEquals(0.2D, rows.get(3).ms(), 1e-9);
        assertEquals(PerformanceGauge.Scale.EFFECT, rows.get(3).scale());
    }

    @Test
    void theGpuAndCpuEachHaveTheBudget() {
        var rows = PerformanceGauge.rows(LABELS, new PerformanceGauge.Frame(20D, 18.5D, 6D), BUDGET, List.of());
        assertEquals(List.of("Frame", "GPU", "CPU", "Mod"), rows.stream().map(PerformanceGauge.Row::label).toList());
        assertTrue(rows.get(1).over(), "the GPU holds the frame back");
        assertFalse(rows.get(2).over());
        assertEquals(PerformanceGauge.Scale.FRAME, rows.get(2).scale());
        // The whole game's rows, then the mod's
        assertEquals(List.of(true, true, true, false), rows.stream().map(PerformanceGauge.Row::game).toList());

        // Held back by the game (no input): the frame's row is grayed, the GPU's and CPU's not
        var held = PerformanceGauge.rows(LABELS, new PerformanceGauge.Frame(33.3D, 2D, 1D, true), BUDGET, List.of());
        assertEquals(List.of(true, false, false), held.subList(0, 3).stream().map(PerformanceGauge.Row::idle).toList());

        // Not measured on the GPU: no row for it
        var cpuOnly = PerformanceGauge.rows(LABELS, new PerformanceGauge.Frame(20D, Double.NaN, 6D), BUDGET, List.of());
        assertEquals(List.of("Frame", "CPU", "Mod"), cpuOnly.stream().map(PerformanceGauge.Row::label).toList());
    }

    @Test
    void aFramePastTheBudgetIsOver() {
        var rows = rows(64.6D, List.of());
        assertTrue(rows.get(0).over());
        assertFalse(rows.get(1).over());
        assertEquals(0D, rows.get(1).ms());
    }

    @Test
    void withoutGpuTimesTheCpusCount() {
        var rows = rows(20D, List.of(new PerformanceGauge.Reading("Heat Haze", Double.NaN, 1.5D)));
        assertEquals(1.5D, rows.get(2).ms(), 1e-9);
    }

    @Test
    void anIdleEffectKeepsItsLastValueOutOfTheTotal() {
        var rows = rows(20D, List.of(
                new PerformanceGauge.Reading("Heat Haze", 1.5D, 0.1D),
                new PerformanceGauge.Reading("Lightning", 0.4D, 0.2D).asIdle()));
        var lightning = rows.get(3);
        assertEquals("Lightning", lightning.label());
        assertTrue(lightning.idle());
        assertEquals(0.4D, lightning.ms(), 1e-9);
        // Not drawing now: not in the mod's total
        assertEquals(1.5D, rows.get(1).ms(), 1e-9);
        assertFalse(rows.get(2).idle());
    }

    @Test
    void tickRowsNameTheirHandlerAndStayOutOfTheFrame() {
        var rows = PerformanceGauge.tickRows(BUDGET, List.of(new PerformanceGauge.Reading("Ground Fog Handler", 0D, 0.3D),
                new PerformanceGauge.Reading("Shore Waves", 0D, 0.044D).asIdle()));
        assertEquals(List.of("Ground Fog", "Shore Waves"), rows.stream().map(PerformanceGauge.Row::label).toList());
        assertEquals(0.3D / BUDGET, rows.get(0).share(), 1e-9);
        assertTrue(rows.get(1).idle());
        assertEquals(PerformanceGauge.Scale.EFFECT, rows.get(0).scale());
    }

    @Test
    void anEffectsColorsTurnWhereTheAdvisorSpeaksUp() {
        var effect = PerformanceGauge.Scale.EFFECT;
        int green = PerformanceGauge.color(0D, effect);
        int yellow = PerformanceGauge.color(PerformanceWindow.NAMED_SHARE, effect);
        int red = PerformanceGauge.color(PerformanceWindow.HINT_SHARE, effect);
        assertEquals(0x40C040, green);
        assertEquals(0xE0D040, yellow);
        assertEquals(0xE04040, red);
        assertEquals(red, PerformanceGauge.color(0.9D, effect));
        // Between, blended
        int half = PerformanceGauge.color(PerformanceWindow.NAMED_SHARE / 2D, effect);
        assertNotEquals(green, half);
        assertNotEquals(yellow, half);
    }

    @Test
    void theFramesColorsTurnNearTheBudget() {
        var frame = PerformanceGauge.Scale.FRAME;
        assertEquals(0xE0D040, PerformanceGauge.color(0.75D, frame));
        assertEquals(0xE04040, PerformanceGauge.color(1D, frame));
        assertEquals(0xE04040, PerformanceGauge.color(3D, frame));
        // Half the budget: still on the green side
        int half = PerformanceGauge.color(0.5D, frame);
        assertTrue(((half >> 8) & 0xFF) > ((half >> 16) & 0xFF), Integer.toHexString(half));
    }
}
