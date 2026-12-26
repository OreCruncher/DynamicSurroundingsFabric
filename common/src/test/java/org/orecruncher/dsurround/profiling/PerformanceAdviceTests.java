// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.GroundFogQuality;
import org.orecruncher.dsurround.config.PresetLoaderTests;
import org.orecruncher.dsurround.effects.RenderTimer;
import org.orecruncher.dsurround.effects.RenderTimers;
import org.orecruncher.dsurround.lib.config.ConfigPreset;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for what the performance advisor suggests for each effect: every effect has an entry, every step applies, and
 * the first step that changes something is the one offered.
 */
public class PerformanceAdviceTests {

    // The configuration's defaults name game classes
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static PerformanceWindow.Assessment assessment(double frameCpu, Map<String, double[]> effects) {
        var window = new PerformanceWindow();
        for (int i = 0; i < PerformanceWindow.SECONDS; i++)
            window.add(new PerformanceWindow.Sample(40D, PerformanceWindow.budget(260), frameCpu, true, effects));
        return window.assess();
    }

    private static PerformanceWindow.Assessment none() {
        return assessment(4D, Map.of());
    }

    @Test
    void everyEffectHasAnEntry() {
        var effects = RenderTimers.ALL.stream().map(RenderTimer::name).filter(name -> !name.startsWith("- ")).toList();
        assertEquals(new HashSet<>(effects), PerformanceAdvice.STEPS.keySet());
        var names = RenderTimers.ALL.stream().map(RenderTimer::name).toList();
        assertTrue(names.contains(PerformanceAdvice.GPU_DUST));
        assertTrue(names.containsAll(PerformanceAdvice.DEPTH_READERS));
    }

    @Test
    void everyStepApplies() {
        var steps = new java.util.ArrayList<PerformanceAdvice.Step>();
        PerformanceAdvice.STEPS.values().forEach(steps::addAll);
        steps.add(PerformanceAdvice.CPU_DROPS);
        for (var step : steps) {
            var config = new Configuration();
            var problems = new ConfigPreset("step", null, null, false, step.values()).apply(config);
            assertEquals(List.of(), problems, step.toString());
        }
    }

    @Test
    void idsAreUniqueAndFindTheirEffect() {
        assertEquals("aurora_cinematic", PerformanceAdvice.id("Aurora (cinematic)"));
        assertEquals("particles_mist", PerformanceAdvice.id("Particles: Mist"));
        var ids = new HashSet<String>();
        for (var effect : PerformanceAdvice.STEPS.keySet()) {
            assertTrue(ids.add(PerformanceAdvice.id(effect)), effect);
            assertEquals(effect, PerformanceAdvice.byId(PerformanceAdvice.id(effect)).orElseThrow());
        }
        assertTrue(PerformanceAdvice.adjustable().contains("Scene Depth"));
        assertFalse(PerformanceAdvice.adjustable().contains("Lightning"));
    }

    @Test
    void theFirstStepThatChangesSomethingIsOffered() {
        var config = new Configuration();
        config.fogOptions.groundFogQuality = GroundFogQuality.FANCY;
        var fancy = PerformanceAdvice.suggest("Ground Fog", none(), config).orElseThrow();
        assertFalse(fancy.step().off());
        assertEquals("FAST", fancy.preset().values().get("fogOptions.groundFogQuality").getAsString());

        // Fast already, as the mod comes: what is left is turning it off
        var fast = PerformanceAdvice.suggest("Ground Fog", none(), new Configuration()).orElseThrow();
        assertTrue(fast.step().off());

        config.fogOptions.groundFogQuality = GroundFogQuality.FAST;
        config.fogOptions.enableGroundFog = false;
        assertTrue(PerformanceAdvice.suggest("Ground Fog", none(), config).isEmpty());
        assertTrue(PerformanceAdvice.suggest("Lightning", none(), config).isEmpty());
    }

    @Test
    void gpuDustOnASlowCardIsMovedToTheCpu() {
        var dusty = Map.of("Precipitation", new double[]{2.6D, 0.3D}, "- Dust on the GPU", new double[]{1.8D, 0.05D});
        var config = new Configuration();
        var roomy = PerformanceAdvice.suggest("Precipitation", assessment(4D, dusty), config).orElseThrow();
        assertEquals(PerformanceAdvice.CPU_DROPS, roomy.step());

        // The CPU is busy already: the Low preset's density and range instead
        var busy = PerformanceAdvice.suggest("Precipitation", assessment(12D, dusty), config).orElseThrow();
        assertTrue(busy.step().values().containsKey("weatherOptions.precipitation.precipitationDensity"));

        // Rain: the GPU's drops cost less than the CPU's, so they stay
        var rain = Map.of("Precipitation", new double[]{2.6D, 0.3D}, "- Drops on the GPU", new double[]{1.8D, 0.05D});
        var rainy = PerformanceAdvice.suggest("Precipitation", assessment(4D, rain), config).orElseThrow();
        assertNotEquals(PerformanceAdvice.CPU_DROPS, rainy.step());
    }

    @Test
    void theScenesDepthIsItsCostliestReaders() {
        var effects = Map.of("Scene Depth", new double[]{2.1D, 0.1D},
                "Particles: Mist", new double[]{0.4D, 0.1D},
                "Point Lights", new double[]{1.2D, 0.1D});
        var suggestion = PerformanceAdvice.suggest("Scene Depth", assessment(4D, effects), new Configuration()).orElseThrow();
        assertTrue(suggestion.step().values().containsKey("fireflyOptions.enableLight"));
        assertTrue(PerformanceAdvice.suggest("Scene Depth", none(), new Configuration()).isEmpty());
    }

    @Test
    void theLowPresetTurnsOffAndLowers() {
        var config = new Configuration();
        var low = PresetLoaderTests.modPresets(config).stream().filter(p -> p.id().equals("low")).findFirst().orElseThrow();
        assertTrue(PerformanceAdvice.turnsOff(low, "Heat Haze"));
        assertTrue(PerformanceAdvice.turnsOff(low, "Point Lights"));
        assertTrue(PerformanceAdvice.turnsOff(low, "Particles: Mist"));
        assertTrue(PerformanceAdvice.turnsOff(low, "Clouds"));
        assertTrue(PerformanceAdvice.lowers(low, "Ground Fog"));
        assertTrue(PerformanceAdvice.lowers(low, "Precipitation"));
        assertTrue(PerformanceAdvice.lowers(low, "Aurora (realistic)"));
        assertFalse(PerformanceAdvice.lowers(low, "Heat Haze"));
        assertFalse(PerformanceAdvice.turnsOff(low, "Ground Fog"));
    }
}
