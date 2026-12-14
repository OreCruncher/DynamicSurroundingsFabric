// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.commands.handlers;

import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.profiling.PerformanceAdvisor;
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
        var messages = PerformanceCommandHandler.report(new Configuration(), run(3, 20D, Map.of()), 30, false, true);
        assertEquals(List.of("dsurround.command.dsperf.measuring"), messages.stream().map(PerformanceCommandHandlerTests::key).toList());
        var seconds = ((TranslatableContents) messages.getFirst().getContents()).getArgs()[0];
        assertEquals(30 + PerformanceWindow.LEAST_SECONDS - 3, seconds);
    }

    @Test
    void withinBudgetListsTheEffects() {
        var messages = PerformanceCommandHandler.report(new Configuration(),
                run(PerformanceWindow.SECONDS, 8D, Map.of("Heat Haze", new double[]{0.5D, 0.1D}, "Lightning", new double[]{0.01D, 0D})), 0, false, true);
        var keys = messages.stream().map(PerformanceCommandHandlerTests::key).toList();
        // Lightning costs too little to list
        assertEquals(List.of("dsurround.command.dsperf.within", "dsurround.command.dsperf.effect"), keys);
        // Heat haze on, as the mod comes: a button to turn it off
        assertEquals(2, messages.get(1).getSiblings().size());
    }

    @Test
    void theGamesOwnFrameSaysSo() {
        var assessment = run(PerformanceWindow.SECONDS, 46.5D, Map.of("Scene Depth", new double[]{2.1D, 0.1D}));
        var messages = PerformanceCommandHandler.report(new Configuration(), assessment, 0, false, true);
        var keys = messages.stream().map(PerformanceCommandHandlerTests::key).toList();
        assertEquals("dsurround.command.dsperf.over", keys.getFirst());
        // Then a profile recording, to show where the time goes
        assertEquals(List.of("dsurround.command.dsperf.game_bound", "dsurround.command.dsperf.profile"),
                keys.subList(keys.size() - 2, keys.size()));

        // Without the Flight Recorder, no recording is offered
        var noProfile = PerformanceCommandHandler.report(new Configuration(), assessment, 0, false, false);
        assertEquals("dsurround.command.dsperf.game_bound", key(noProfile.getLast()));
    }

    @Test
    void withinBudgetOffersNoRecording() {
        var messages = PerformanceCommandHandler.report(new Configuration(), run(PerformanceWindow.SECONDS, 8D, Map.of()), 0, false, true);
        assertFalse(messages.stream().map(PerformanceCommandHandlerTests::key).toList().contains("dsurround.command.dsperf.profile"));
    }

    @Test
    void framesNotTimedSaysWhy() {
        // Another mod's change to the game's frame: nothing is ever measured, rather than measuring forever
        var messages = PerformanceCommandHandler.report(new Configuration(), run(0, 20D, Map.of()), 0, true, true);
        assertEquals(List.of("dsurround.command.dsperf.no_frames"), messages.stream().map(PerformanceCommandHandlerTests::key).toList());
    }

    private static PerformanceAdvisor.Change change(boolean off, double frameMs, double auroraMs) {
        return new PerformanceAdvisor.Change("Aurora (cinematic)", off,
                run(PerformanceWindow.SECONDS, frameMs, Map.of("Aurora (cinematic)", new double[]{auroraMs, 0.2D})));
    }

    private static Object argument(Component message, int index) {
        return ((TranslatableContents) message.getContents()).getArgs()[index];
    }

    private static List<String> siblingKeys(Component message) {
        return message.getSiblings().stream()
                .filter(c -> c.getContents() instanceof TranslatableContents)
                .map(PerformanceCommandHandlerTests::key)
                .toList();
    }

    @Test
    void theFollowUpSetsAfterAgainstBefore() {
        // The cinematic aurora at Fancy, then Fast, at 35% clock: 14.2 then 4.3 ms frames
        var now = run(PerformanceAdvisor.FOLLOW_UP_SECONDS, 4.3D, Map.of("Aurora (cinematic)", new double[]{4.0D, 0.1D}));
        var message = PerformanceCommandHandler.followUp(change(false, 14.2D, 13.9D), now, true);
        assertEquals("dsurround.command.dsperf.after.down", key(message));
        assertEquals("14.2", argument(message, 1));
        assertEquals("4.3", argument(message, 2));
        assertEquals(70, argument(message, 3));
        assertEquals(233, argument(message, 4));
        assertEquals(List.of("dsurround.command.dsperf.after.within", "dsurround.command.dsperf.after.effect"), siblingKeys(message));
    }

    @Test
    void anEffectThatHasntDrawnSinceIsntClaimed() {
        // Turned down, not off, and the aurora faded meanwhile: its saving can't be told
        var now = run(PerformanceAdvisor.FOLLOW_UP_SECONDS, 30D, Map.of());
        var message = PerformanceCommandHandler.followUp(change(false, 40D, 13.9D), now, true);
        // Still over budget: the advice again, and a profile recording
        assertEquals(List.of("dsurround.command.dsperf.after.over", "dsurround.command.dsperf.after.not_drawn",
                "dsurround.command.dsperf.show", "dsurround.command.dsperf.profile.button"), siblingKeys(message));

        // Turned off: it costs nothing now, which is the point
        var off = PerformanceCommandHandler.followUp(change(true, 40D, 13.9D), now, false);
        assertEquals("dsurround.command.dsperf.after.off", key(off));
        assertTrue(siblingKeys(off).contains("dsurround.command.dsperf.after.effect"));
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
