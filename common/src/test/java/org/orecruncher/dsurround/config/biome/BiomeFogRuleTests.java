// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.biome;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.config.BiomeTrait;
import org.orecruncher.dsurround.config.ScriptDefinitionLoader;
import org.orecruncher.dsurround.lib.resources.DiscoveredResource;
import org.orecruncher.dsurround.lib.scripting.ScriptDefinitions;
import org.orecruncher.dsurround.lib.scripting.engine.ScriptEngine;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for which biomes the shipped biome rules fill with fog, sky fog ({@code fogDensity}) and ground fog
 * ({@code groundFog}), and give heat haze ({@code heatHaze}), by running the rules' selectors against sets of traits.
 */
public class BiomeFogRuleTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record FogRule(String selector, String density) {
    }

    private static List<FogRule> fogRules(String property) throws Exception {
        try (var stream = Objects.requireNonNull(BiomeFogRuleTests.class.getResourceAsStream("/assets/dsurround/dsconfigs/biomes.json"))) {
            var rules = new ArrayList<FogRule>();
            for (var element : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject rule = element.getAsJsonObject();
                if (rule.has(property))
                    rules.add(new FogRule(rule.get("biomeSelector").getAsString(), rule.get(property).getAsString()));
            }
            assertFalse(rules.isEmpty());
            return rules;
        }
    }

    private static ScriptDefinitions shippedDefinitions() throws Exception {
        try (var stream = Objects.requireNonNull(BiomeFogRuleTests.class.getResourceAsStream("/assets/dsurround/dsconfigs/scripts.json"))) {
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var problems = new ArrayList<String>();
            var definitions = ScriptDefinitionLoader.load(List.of(new DiscoveredResource<>("dsurround", json)), problems::add, replaced -> {});
            assertEquals(List.of(), problems);
            return definitions;
        }
    }

    /**
     * The densities of {@code property} the rules give a biome with these traits, and no others; a selector reading
     * anything but the traits fails the test rather than guessing
     */
    private static List<String> densitiesFor(String property, Set<BiomeTrait> traits) throws Exception {
        var engine = new ScriptEngine();
        // As the selectors write them
        for (var trait : BiomeTrait.values())
            engine.defineVariable(trait.name(), () -> traits.contains(trait));
        // Rules naming biomes by id or name (frozen oceans, the void) name none of these
        engine.property("biome.getId", () -> "test:biome");
        engine.property("biome.getName", () -> "Test Biome");
        // Named by definitions (def.isTemperate()), so they compile; a fog rule reading one fails rather than guesses
        for (var unknown : List.of("biome.getTemperature", "biome.getRainfall"))
            engine.property(unknown, () -> {
                throw new IllegalStateException("a fog rule reads " + unknown);
            });
        // The shipped constants and biome functions (def.isHaunted() and the like), as the game defines them
        var problems = new ArrayList<String>();
        shippedDefinitions().defineIn(engine, ScriptDefinitions.Section.BIOME, problems::add);
        assertEquals(List.of(), problems);
        var densities = new ArrayList<String>();
        for (var rule : fogRules(property)) {
            var result = engine.compile(rule.selector()).eval();
            if (Boolean.TRUE.equals(result))
                densities.add(rule.density());
        }
        return densities;
    }

    private static List<String> fogFor(Set<BiomeTrait> traits) throws Exception {
        return densitiesFor("fogDensity", traits);
    }

    private static List<String> groundFogFor(Set<BiomeTrait> traits) throws Exception {
        return densitiesFor("groundFog", traits);
    }

    private static List<String> heatHazeFor(BiomeTrait... traits) throws Exception {
        return densitiesFor("heatHaze", Set.of(traits));
    }

    @Test
    void desertsAndBadlandsHazeTheMost() throws Exception {
        // As VanillaBiomeAnalyzer types them
        assertEquals(List.of("1.0"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.DESERT, BiomeTrait.HOT, BiomeTrait.DRY,
                BiomeTrait.SANDY, BiomeTrait.SPARSE_VEGETATION));
        assertEquals(List.of("1.0"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.BADLANDS, BiomeTrait.WASTELAND,
                BiomeTrait.HOT, BiomeTrait.DRY, BiomeTrait.SPARSE_VEGETATION, BiomeTrait.SANDY));
        // A mod's hot, dry wasteland typed neither desert nor badlands
        assertEquals(List.of("1.0"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.WASTELAND, BiomeTrait.HOT, BiomeTrait.DRY,
                BiomeTrait.DEAD));
    }

    @Test
    void aridLandWithPlantsOnItHazesLess() throws Exception {
        assertEquals(List.of("0.6"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.DESERT, BiomeTrait.LUSH, BiomeTrait.HOT,
                BiomeTrait.DRY));
    }

    @Test
    void savannasHazeSome() throws Exception {
        assertEquals(List.of("0.4"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.SAVANNA, BiomeTrait.HOT, BiomeTrait.DRY,
                BiomeTrait.SPARSE_VEGETATION));
        assertEquals(List.of("0.4"), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.SAVANNA, BiomeTrait.PLATEAU,
                BiomeTrait.HOT, BiomeTrait.DRY, BiomeTrait.SPARSE_VEGETATION));
    }

    @Test
    void wetColdWateryOrOtherworldlyLandDoesnt() throws Exception {
        assertEquals(List.of(), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.JUNGLE, BiomeTrait.FOREST, BiomeTrait.HOT,
                BiomeTrait.WET, BiomeTrait.DENSE_VEGETATION));
        assertEquals(List.of(), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.PLAINS, BiomeTrait.TEMPERATE));
        assertEquals(List.of(), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.WASTELAND, BiomeTrait.COLD, BiomeTrait.DRY));
        assertEquals(List.of(), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.BEACH, BiomeTrait.HOT, BiomeTrait.DRY));
        // The Nether's haze is the dimension's (dimensions.json), not its biomes'
        assertEquals(List.of(), heatHazeFor(BiomeTrait.NETHER, BiomeTrait.HOT, BiomeTrait.DRY, BiomeTrait.WASTELAND));
        // Caves under a desert, and being inside or underground
        assertEquals(List.of(), heatHazeFor(BiomeTrait.OVERWORLD, BiomeTrait.UNDERGROUND, BiomeTrait.CAVE, BiomeTrait.HOT,
                BiomeTrait.DRY));
        assertEquals(List.of(), heatHazeFor(BiomeTrait.SYNTHETIC, BiomeTrait.INSIDE));
    }

    @Test
    void aSpookyForestIsFoggy() throws Exception {
        // Some fog in the sky; the heavy mist lies on the ground
        var traits = Set.of(BiomeTrait.OVERWORLD, BiomeTrait.FOREST, BiomeTrait.SPOOKY, BiomeTrait.DENSE_VEGETATION);
        assertEquals(List.of("medium"), fogFor(traits));
        assertEquals(List.of("heavy"), groundFogFor(traits));
    }

    @Test
    void aSpookyCaveIsNot() throws Exception {
        // Regression: Biomes O' Plenty's spider nest is spooky and underground, and filled with heavy fog, thickening
        // with depth as more of the area around the player became it
        var traits = Set.of(BiomeTrait.OVERWORLD, BiomeTrait.UNDERGROUND, BiomeTrait.CAVE, BiomeTrait.SPOOKY);
        assertEquals(List.of(), fogFor(traits));
        assertEquals(List.of(), groundFogFor(traits));
    }

    @Test
    void theDeepDarkIsNot() throws Exception {
        // It has a darkness of its own
        var traits = Set.of(BiomeTrait.OVERWORLD, BiomeTrait.UNDERGROUND, BiomeTrait.CAVE, BiomeTrait.SPOOKY,
                BiomeTrait.RARE, BiomeTrait.TEMPERATE);
        assertEquals(List.of(), fogFor(traits));
        assertEquals(List.of(), groundFogFor(traits));
    }
}
