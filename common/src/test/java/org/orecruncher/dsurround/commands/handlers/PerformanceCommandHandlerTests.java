// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.profiling.PerformanceWindow;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for what /dsperf says: still measuring, within budget, and a frame that is the game's own.
 */
public class PerformanceCommandHandlerTests {

    // The configuration's defaults name game classes
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static String key(Component message) {
        return ((TranslatableContents) message.getContents()).getKey();
    }

    private static PerformanceWindow.Assessment run(int seconds, double frameMs, Map<String, double[]> effects) {
        var window = new PerformanceWindow();
        for (int i = 0; i < seconds; i++)
            window.add(new PerformanceWindow.Sample(frameMs, PerformanceWindow.budget(260), 6D, true, effects));
        return window.assess();
    }

    @Test
    void stillMeasuringSaysHowLong() {
        var messages = PerformanceCommandHandler.report(new Configuration(), run(3, 20D, Map.of()), 30);
        assertEquals(List.of("dsurround.command.dsperf.measuring"), messages.stream().map(PerformanceCommandHandlerTests::key).toList());
        var seconds = ((TranslatableContents) messages.getFirst().getContents()).getArgs()[0];
        assertEquals(30 + PerformanceWindow.LEAST_SECONDS - 3, seconds);
    }

    @Test
    void withinBudgetListsTheEffects() {
        var messages = PerformanceCommandHandler.report(new Configuration(),
                run(PerformanceWindow.SECONDS, 8D, Map.of("Heat Haze", new double[]{0.5D, 0.1D}, "Lightning", new double[]{0.01D, 0D})), 0);
        var keys = messages.stream().map(PerformanceCommandHandlerTests::key).toList();
        // Lightning costs too little to list
        assertEquals(List.of("dsurround.command.dsperf.within", "dsurround.command.dsperf.effect"), keys);
        // Heat haze on, as the mod comes: a button to turn it off
        assertEquals(2, messages.get(1).getSiblings().size());
    }

    @Test
    void theGamesOwnFrameSaysSo() {
        var messages = PerformanceCommandHandler.report(new Configuration(), run(PerformanceWindow.SECONDS, 46.5D,
                Map.of("Scene Depth", new double[]{2.1D, 0.1D})), 0);
        var keys = messages.stream().map(PerformanceCommandHandlerTests::key).toList();
        assertEquals("dsurround.command.dsperf.over", keys.getFirst());
        assertEquals("dsurround.command.dsperf.game_bound", keys.getLast());
    }

    @Test
    void hintsTurnOffAndOn() {
        var config = new Configuration();
        assertEquals("dsurround.command.dsperf.hints.off", key(PerformanceCommandHandler.hints(config, false)));
        assertFalse(config.generalOptions.performanceHints);
        assertEquals("dsurround.command.dsperf.hints.on", key(PerformanceCommandHandler.hints(config, true)));
        assertTrue(config.generalOptions.performanceHints);
    }

    @Test
    void anUnknownEffectIsRefused() {
        var messages = PerformanceCommandHandler.apply(new Configuration(), "nothing");
        assertEquals("dsurround.command.dsperf.apply.unknown", key(messages.getFirst()));
        assertTrue(PerformanceCommandHandler.ids().contains("heat_haze"));
        assertFalse(PerformanceCommandHandler.ids().contains("lightning"));
    }
}
