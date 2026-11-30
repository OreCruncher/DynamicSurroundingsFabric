// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.resources.DiscoveredResource;
import org.orecruncher.dsurround.lib.scripting.Script;
import org.orecruncher.dsurround.lib.scripting.ScriptDefinitions.Section;
import org.orecruncher.dsurround.lib.scripting.ScriptDefinitions;
import org.orecruncher.dsurround.lib.system.ISystemClock;
import org.orecruncher.dsurround.lib.threading.RecordingLog;
import org.orecruncher.dsurround.runtime.BiomeConditionEvaluator;
import org.orecruncher.dsurround.runtime.ConditionEvaluator;
import org.orecruncher.dsurround.runtime.PlatformFunctions;
import org.orecruncher.dsurround.testing.Evaluators;
import org.orecruncher.dsurround.testing.Fakes;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for reading scripts.json files: their sections, what a later file replaces, what is refused, and the file the
 * mod ships, through the game's own script engines.
 */
public class ScriptDefinitionLoaderTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final String MOD_FILE = "/assets/dsurround/dsconfigs/scripts.json";

    private final List<String> problems = new ArrayList<>();
    private final List<String> replaced = new ArrayList<>();

    private static DiscoveredResource<JsonElement> file(String namespace, String json) {
        return new DiscoveredResource<>(namespace, JsonParser.parseString(json));
    }

    private static DiscoveredResource<JsonElement> modFile() {
        try (var stream = ScriptDefinitionLoaderTests.class.getResourceAsStream(MOD_FILE)) {
            return new DiscoveredResource<>("dsurround", JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SafeVarargs
    private ScriptDefinitions load(DiscoveredResource<JsonElement>... files) {
        return ScriptDefinitionLoader.load(List.of(files), this.problems::add, this.replaced::add);
    }

    @Test
    void sectionsGiveConstantsAndEachKindOfFunction() {
        var definitions = this.load(file("dsurround", """
                {
                  "_comment": "skipped",
                  "constants": { "CHANCE": 0.1, "ON": true, "NAME": "ghost", "_note": "skipped" },
                  "biome": { "isHaunted": "SPOOKY" },
                  "conditions": { "isHalloween": "platform.isCurrentDateInRangeOf(10, 31, 7)" }
                }"""));
        assertEquals(List.of(), this.problems);
        var all = definitions.definitions();
        assertEquals(5, all.size());
        assertEquals(0.1D, all.get("def.CHANCE").value());
        assertEquals(true, all.get("def.ON").value());
        assertEquals("ghost", all.get("def.NAME").value());
        assertEquals(Section.BIOME, all.get("def.isHaunted").section());
        assertEquals(Section.CONDITIONS, all.get("def.isHalloween").section());
        assertEquals("[dsurround] scripts.json", all.get("def.CHANCE").source());
    }

    @Test
    void aLaterFileReplacesOursWhateverItWas() {
        // Listed alphabetically, as the resource manager lists them: ours still comes first
        var definitions = this.load(
                file("apack", """
                        { "conditions": { "CHANCE": "0.5" }, "constants": { "isHalloween": false } }"""),
                file("dsurround", """
                        { "constants": { "CHANCE": 0.1 }, "conditions": { "isHalloween": "true", "kept": "1" } }"""));
        var all = definitions.definitions();
        assertEquals(Section.CONDITIONS, all.get("def.CHANCE").section(), "a constant replaced by a function");
        assertEquals(false, all.get("def.isHalloween").value());
        assertEquals("1", all.get("def.kept").value());
        assertEquals(List.of(
                "def.CHANCE from [apack] scripts.json replaces the constant from [dsurround] scripts.json",
                "def.isHalloween from [apack] scripts.json replaces the conditions function from [dsurround] scripts.json"), this.replaced);
    }

    @Test
    void whatCantBeADefinitionIsDescribedAndLeftOut() {
        var definitions = this.load(file("apack", """
                {
                  "functions": { "x": "1" },
                  "biome": [ "SPOOKY" ],
                  "constants": { "def.CHANCE": 1, "2fast": 1, "LIST": [1], "NOTHING": null },
                  "conditions": { "blank": " ", "number": 3, "fine": "true" }
                }"""));
        assertEquals(List.of("def.fine"), List.copyOf(definitions.definitions().keySet()));
        assertEquals(8, this.problems.size(), this.problems.toString());
        assertTrue(this.problems.stream().allMatch(p -> p.startsWith("[apack] scripts.json: ")), this.problems.toString());
        assertTrue(this.problems.contains("[apack] scripts.json: unknown section 'functions' (constants, biome or conditions)"));
        assertTrue(this.problems.contains("[apack] scripts.json: constant def.LIST must be true or false, a number, or a string"));
        assertTrue(this.problems.contains("[apack] scripts.json: def.number must be an expression, in a string"));
    }

    @Test
    void aFileThatIsNotAnObjectIsDescribed() {
        this.load(file("apack", "[1, 2]"));
        assertEquals(List.of("[apack] scripts.json: not an object of sections"), this.problems);
    }

    // The game's conditions engine, with every variable set, and the time of day it is told
    private static ConditionEvaluator conditions(RecordingLog log, String now) {
        return Evaluators.conditions(log, Fakes.of(ISystemClock.class, Map.of("getUtcNow", args -> Instant.parse(now))));
    }

    @Test
    void everyDefinitionTheShippedConfigsUseIsDefined() throws Exception {
        // A mistyped def. name in a rule would only fail that rule, quietly: a sound that never plays
        var defined = this.load(modFile()).definitions();
        var anchor = Objects.requireNonNull(ScriptDefinitionLoaderTests.class.getResource("/assets/dsurround/lang/en_us.json"));
        var assets = Path.of(anchor.toURI()).getParent().getParent().getParent();
        var used = Pattern.compile("def\\.[A-Za-z_][A-Za-z0-9_]*");
        var missing = new ArrayList<String>();
        int found = 0;
        try (Stream<Path> files = Files.walk(assets)) {
            for (var file : files.filter(f -> f.toString().endsWith(".json") && f.toString().replace('\\', '/').contains("/dsconfigs/")).toList()) {
                if (file.getFileName().toString().equals("scripts.json"))
                    continue;
                var matcher = used.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    found++;
                    if (!defined.containsKey(matcher.group()))
                        missing.add(assets.relativize(file) + ": " + matcher.group());
                }
            }
        }
        assertTrue(found > 0, "the configs use definitions");
        assertEquals(List.of(), missing);
    }

    @Test
    void theShippedDefinitionsAllWorkInTheGamesEngines() {
        var definitions = this.load(modFile());
        assertEquals(List.of(), this.problems, "the file reads cleanly");
        assertFalse(definitions.definitions().isEmpty());

        var log = new RecordingLog();
        var halloween = conditions(log, "2026-10-31T12:00:00Z");
        halloween.defineScripts(definitions, this.problems::add);
        var biomes = new BiomeConditionEvaluator(Fakes.of(IBiomeLibrary.class, Map.of()), log, new PlatformFunctions(Fakes.of(ISystemClock.class, Map.of())));
        biomes.define(definitions, this.problems::add);
        assertEquals(List.of(), this.problems, "every function compiles in its own engine");

        // The apparition rules in biomes.json
        var chance = new Script("def.APPARITION_CHANCE * def.halloweenFactor()");
        assertEquals(0.3D, (Double) halloween.eval(chance), 1e-9D, "three times as likely at Halloween");
        var march = conditions(log, "2026-03-15T12:00:00Z");
        march.defineScripts(definitions, this.problems::add);
        assertEquals(0.1D, (Double) march.eval(chance), 1e-9D);
        assertEquals(List.of(), log.at(IModLog.Level.ERROR).stream().map(RecordingLog.Entry::message).toList());
    }

    private static final Pattern FUNCTION_CALL = Pattern.compile("def\\.([A-Za-z_][A-Za-z0-9_]*)\\(\\)");

    // A function's text with the functions it calls written in, and the sun angle in place of getCelestialAngle()
    private static String inlined(ScriptDefinitions definitions, String function, String angle) {
        var text = ((String) definitions.definitions().get("def." + function).value())
                .replace("diurnal.getCelestialAngle()", angle);
        return FUNCTION_CALL.matcher(text).replaceAll(m -> "(" + inlined(definitions, m.group(1), angle) + ")");
    }

    // A conditions function of the shipped file at a sun angle, in degrees from noon: nothing ticks the test engine's
    // diurnal variables, so the angle goes into the function's text, a share of the day as getCelestialAngle() gives it
    private double atSunAngle(ScriptDefinitions definitions, String function, double degrees) {
        var log = new RecordingLog();
        var engine = conditions(log, "2026-03-15T12:00:00Z");
        engine.defineScripts(definitions, this.problems::add);
        var text = inlined(definitions, function, Double.toString(degrees / 360D));
        var value = ((Number) engine.eval(new Script(text))).doubleValue();
        assertEquals(List.of(), log.at(IModLog.Level.ERROR).stream().map(RecordingLog.Entry::message).toList());
        return value;
    }

    @Test
    void dayAndNightLoopsCrossThroughSunsetAndSunrise() {
        var definitions = this.load(modFile());
        // DayCycle's sunset is 79 to 94 degrees, its sunrise 259 to 274: the day's loops are whole until sunset, the
        // night's from its end until sunrise, and the two cross between
        assertEquals(0D, this.atSunAngle(definitions, "nightness", 0D), 1e-9D, "noon");
        assertEquals(0D, this.atSunAngle(definitions, "nightness", 78.9D), 1e-3D, "before sunset");
        assertEquals(0.5D, this.atSunAngle(definitions, "nightness", 86.5D), 0.02D, "halfway through sunset");
        assertEquals(1D, this.atSunAngle(definitions, "nightness", 94.1D), 1e-3D, "sunset over");
        assertEquals(1D, this.atSunAngle(definitions, "nightness", 180D), 1e-9D, "midnight");
        assertEquals(1D, this.atSunAngle(definitions, "nightness", 258.9D), 1e-3D, "before sunrise");
        assertEquals(0.5D, this.atSunAngle(definitions, "nightness", 266.5D), 0.02D, "halfway through sunrise");
        assertEquals(0D, this.atSunAngle(definitions, "nightness", 274.1D), 1e-3D, "sunrise over");
        // As loud together as either alone, all the way through
        for (double degrees = 75D; degrees <= 100D; degrees += 0.5D) {
            double day = this.atSunAngle(definitions, "dayShare", degrees);
            double night = this.atSunAngle(definitions, "nightShare", degrees);
            assertEquals(1D, day * day + night * night, 1e-9D, degrees + " degrees");
        }
        assertEquals(List.of(), this.problems);
    }

    @Test
    void animalCallsComeMostAtDawnAndLeastAtNight() {
        var definitions = this.load(modFile());
        double noon = this.atSunAngle(definitions, "callShare", 0D);
        double dusk = this.atSunAngle(definitions, "callShare", 81D);
        double midnight = this.atSunAngle(definitions, "callShare", 180D);
        double dawn = this.atSunAngle(definitions, "callShare", 281D);
        assertEquals(0.7D, noon, 1e-9D);
        assertEquals(0.4D, midnight, 1e-9D);
        assertEquals(2.0D, dawn, 1e-3D, "the dawn chorus, just after sunrise");
        assertTrue(dusk > noon && dusk < dawn, "a smaller rise at dusk: " + dusk);
        // Never a jump: a degree is under 70 ticks
        double last = this.atSunAngle(definitions, "callShare", 0D);
        for (double degrees = 1D; degrees <= 360D; degrees += 1D) {
            double share = this.atSunAngle(definitions, "callShare", degrees % 360D);
            assertTrue(share >= 0.4D - 1e-9D && share <= 2.0D + 1e-9D, degrees + " degrees: " + share);
            assertTrue(Math.abs(share - last) < 0.25D, degrees + " degrees jumps from " + last + " to " + share);
            last = share;
        }
        assertEquals(0.008D * dawn, this.atSunAngle(definitions, "callChance", 281D), 1e-9D);
        assertEquals(List.of(), this.problems);
    }
}
