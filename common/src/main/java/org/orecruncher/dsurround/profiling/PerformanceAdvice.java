// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.profiling;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.config.ConfigPreset;
import org.orecruncher.dsurround.lib.config.ConfigurationData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * What turns each of the mod's effects down, by the name of its render timer (see
 * {@link org.orecruncher.dsurround.effects.RenderTimers}): steps in order, a cheaper choice first and turning it off
 * last. The advisor offers the first step that would change something. A test checks every top-level timer has an
 * entry (some have no steps: they cost little, or nothing short of turning off a whole feature lowers them) and every
 * path is a setting.
 */
public final class PerformanceAdvice {

    /**
     * The GPU dust's part of the precipitation's timer
     */
    static final String GPU_DUST = "- Dust on the GPU";
    static final String SCENE_DEPTH = "Scene Depth";
    /**
     * Drawing particle weather on the CPU rather than the GPU: suggested before anything else when the GPU's dust is
     * most of the precipitation's cost and the CPU has room. On a slow card, dust made on the GPU cost more than made
     * on the CPU, while rain and snow still cost less (bench, chain at 35% GPU clock, 2026-12-14: 0.33 ms a frame
     * more at range 20)
     */
    static final Step CPU_DROPS = step(false, "weatherOptions.precipitation.gpuDrops", false);
    /**
     * The share of a frame's budget the CPU's drawing may already take for the CPU to have room
     */
    static final double CPU_ROOM = 0.5D;

    /**
     * Readers of the scene's depth copy, which is made for them: its cost is theirs
     */
    @Lifetime(Lifetime.Scope.GAME)
    static final List<String> DEPTH_READERS = List.of("Particles: Mist", "Particles: Flames", "Particles: Eye Flames",
            "Streaks", "Point Lights");

    /**
     * One step down
     *
     * @param off    whether it turns the effect off, rather than lowering it
     * @param values each setting's path, and its value
     */
    public record Step(boolean off, Map<String, JsonElement> values) {
    }

    /**
     * A step offered for an effect, as a preset the confirmation screen can show and apply
     */
    public record Suggestion(String effect, Step step, ConfigPreset preset) {
    }

    @Lifetime(Lifetime.Scope.GAME)
    static final Map<String, List<Step>> STEPS = new LinkedHashMap<>();

    static {
        put("Aurora", step(true, "auroraOptions.enableAuroras", false));
        put("Aurora (realistic)",
                step(false, "auroraOptions.realistic.quality", "FAST"),
                step(true, "auroraOptions.enableAuroras", false));
        put("Aurora (cinematic)",
                step(false, "auroraOptions.cinematic.quality", "FAST"),
                step(false, "auroraOptions.style", "REALISTIC"),
                step(true, "auroraOptions.enableAuroras", false));
        put("Rainbow", step(true, "weatherOptions.sky.enableRainbows", false));
        put("Halo", step(true, "weatherOptions.sky.enableHalos", false));
        // The Low preset's
        put("Precipitation",
                new Step(false, values("weatherOptions.precipitation.precipitationDensity", 50,
                        "weatherOptions.precipitation.precipitationRange", 10)),
                step(true, "weatherOptions.precipitation.enableParticlePrecipitation", false));
        put("Ground Fog",
                step(false, "fogOptions.groundFogQuality", "FAST"),
                step(true, "fogOptions.enableGroundFog", false));
        put("Heat Haze", step(true, "fogOptions.enableHeatHaze", false));
        put("Window Frost", step(true, "weatherOptions.enableWindowFrost", false));
        // Its switch is a Scary Content choice, and it costs little
        put("Lightning");
        put("Clouds", step(true, "weatherOptions.sky.enableDynamicClouds", false));
        // Made for its readers: see DEPTH_READERS
        put(SCENE_DEPTH);
        put("Point Lights", new Step(true, values("fireflyOptions.enableLight", false, "flameJetOptions.enableLight", false)));
        // Sparks and molten droplets of flame jets, burning mobs and firespouts: drawn with them
        put("Streaks");
        put("Particles: Mist", step(true, "waterfallOptions.enableMist", false));
        // Flame jets', burning mobs' and firespouts' flames: drawn with them
        put("Particles: Flames");
        put("Particles: Eye Flames", step(true, "blockEffects.skullFlamesEnabled", false));
        put("Particles: Fireflies", step(true, "fireflyOptions.enableFireflies", false));
    }

    private PerformanceAdvice() {
    }

    private static void put(String effect, Step... steps) {
        STEPS.put(effect, List.of(steps));
    }

    private static Step step(boolean off, String path, Object value) {
        return new Step(off, values(path, value));
    }

    private static Map<String, JsonElement> values(Object... pairs) {
        var values = new LinkedHashMap<String, JsonElement>();
        for (int i = 0; i < pairs.length; i += 2) {
            var value = pairs[i + 1];
            values.put((String) pairs[i], switch (value) {
                case Boolean b -> new JsonPrimitive(b);
                case Number number -> new JsonPrimitive(number);
                default -> new JsonPrimitive(value.toString());
            });
        }
        return values;
    }

    /**
     * The effects that can be turned down: those with steps, and the scene's depth, whose steps are its readers'
     */
    public static List<String> adjustable() {
        return STEPS.entrySet().stream()
                .filter(e -> !e.getValue().isEmpty() || e.getKey().equals(SCENE_DEPTH))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * An effect's name as a command takes it: "Aurora (cinematic)" is aurora_cinematic
     */
    public static String id(String effect) {
        return effect.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    /**
     * The effect with an id, among those listed
     */
    public static Optional<String> byId(String id) {
        return STEPS.keySet().stream().filter(effect -> id(effect).equals(id)).findFirst();
    }

    /**
     * The steps for an effect as things stand: the table's, with drawing on the CPU first for the precipitation when
     * the GPU's dust is most of it and the CPU has room, and for the scene's depth its costliest reader's
     */
    static List<Step> steps(String effect, PerformanceWindow.Assessment assessment) {
        if (effect.equals(SCENE_DEPTH)) {
            return DEPTH_READERS.stream()
                    .map(assessment.parts()::get)
                    .filter(cost -> cost != null && cost.cost() > 0D && !STEPS.getOrDefault(cost.name(), List.of()).isEmpty())
                    .max((a, b) -> Double.compare(a.cost(), b.cost()))
                    .map(cost -> STEPS.get(cost.name()))
                    .orElse(List.of());
        }
        var steps = new ArrayList<>(STEPS.getOrDefault(effect, List.of()));
        if (effect.equals("Precipitation")) {
            var whole = assessment.parts().get(effect);
            var dust = assessment.parts().get(GPU_DUST);
            if (whole != null && dust != null && dust.gpu() >= whole.gpu() / 2D
                    && assessment.frameCpu() < assessment.budgetMs() * CPU_ROOM)
                steps.addFirst(CPU_DROPS);
        }
        return steps;
    }

    /**
     * The first step for an effect that would change something in the configuration, as a preset; empty if there is
     * none (it has no steps, or they are all taken)
     */
    public static Optional<Suggestion> suggest(String effect, PerformanceWindow.Assessment assessment, ConfigurationData config) {
        for (var step : steps(effect, assessment)) {
            var preset = new ConfigPreset("advice_" + id(effect), effect, null, false, step.values());
            if (!preset.changes(config).isEmpty())
                return Optional.of(new Suggestion(effect, step, preset));
        }
        return Optional.empty();
    }

    /**
     * Whether a preset turns an effect off: it has every value of one of the effect's steps that turn it off
     */
    public static boolean turnsOff(ConfigPreset preset, String effect) {
        for (var step : STEPS.getOrDefault(effect, List.of())) {
            if (step.off() && step.values().entrySet().stream()
                    .allMatch(e -> sameValue(e.getValue(), preset.values().get(e.getKey()))))
                return true;
        }
        return false;
    }

    /**
     * Whether a preset lowers an effect without turning it off: it has every value of one of its steps that don't
     */
    public static boolean lowers(ConfigPreset preset, String effect) {
        if (turnsOff(preset, effect))
            return false;
        for (var step : STEPS.getOrDefault(effect, List.of())) {
            if (!step.off() && step.values().entrySet().stream()
                    .allMatch(e -> sameValue(e.getValue(), preset.values().get(e.getKey()))))
                return true;
        }
        return false;
    }

    // A choice is written in any case in a presets file
    private static boolean sameValue(JsonElement a, @Nullable JsonElement b) {
        if (b == null)
            return false;
        if (a.isJsonPrimitive() && b.isJsonPrimitive() && a.getAsJsonPrimitive().isString() && b.getAsJsonPrimitive().isString())
            return a.getAsString().equalsIgnoreCase(b.getAsString());
        return a.equals(b);
    }
}
