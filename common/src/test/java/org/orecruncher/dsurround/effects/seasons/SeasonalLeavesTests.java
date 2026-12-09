// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.seasons;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.lib.resources.DiscoveredResource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SeasonalLeavesTests {

    private static final String MOD_FILE = "/assets/dsurround/dsconfigs/seasonal_leaves.json";

    private static JsonElement modFile() {
        try (var stream = SeasonalLeavesTests.class.getResourceAsStream(MOD_FILE)) {
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static DiscoveredResource<JsonElement> file(String namespace, String json) {
        return new DiscoveredResource<>(namespace, JsonParser.parseString(json));
    }

    private static Identifier id(String text) {
        return Objects.requireNonNull(Identifier.tryParse(text));
    }

    @Test
    void theShippedFileLoadsWithoutProblems() {
        var problems = new ArrayList<String>();
        var leaves = SeasonalLeaves.load(List.of(new DiscoveredResource<>("dsurround", modFile())), problems::add);
        assertEquals(List.of(), problems);
        assertTrue(leaves.palettes().containsKey(leaves.defaultPalette()));
        assertEquals(leaves.palettes().get("birch"), leaves.paletteFor(id("minecraft:birch_leaves"), tag -> false));
        // Leaves named nowhere take the default
        assertEquals(leaves.palettes().get("oak"), leaves.paletteFor(id("somemod:odd_leaves"), tag -> false));
    }

    @Test
    void aLaterFileReplacesPalettesBlocksAndTheDefault() {
        var problems = new ArrayList<String>();
        var leaves = SeasonalLeaves.load(List.of(
                file("apack", """
                        {"default": "red", "palettes": {"red": {"colors": [["#FF0000", 1]]}, "birch": {"colors": [["#FFFF00", 1]]}},
                         "leaves": {"minecraft:oak_leaves": "red"}}"""),
                new DiscoveredResource<>("dsurround", modFile())), problems::add);
        assertEquals(List.of(), problems);
        var red = leaves.palettes().get("red");
        assertEquals(red, leaves.paletteFor(id("minecraft:oak_leaves"), tag -> false));
        assertEquals(red, leaves.paletteFor(id("somemod:odd_leaves"), tag -> false));
        assertArrayEquals(new int[]{0xFFFF00}, leaves.palettes().get("birch").colors());
    }

    @Test
    void aBlocksOwnEntryBeatsItsTagAndLaterTagsBeatEarlierOnes() {
        var problems = new ArrayList<String>();
        var leaves = SeasonalLeaves.load(List.of(
                file("dsurround", """
                        {"palettes": {"a": {"colors": [["#000001", 1]]}, "b": {"colors": [["#000002", 1]]}, "c": {"colors": [["#000003", 1]]}},
                         "leaves": {"#minecraft:leaves": "a", "mod:own": "c"}}"""),
                file("zpack", """
                        {"leaves": {"#mod:maples": "b"}}""")), problems::add);
        assertEquals(List.of(), problems);
        var maples = TagKey.create(Registries.BLOCK, id("mod:maples"));
        var all = TagKey.create(Registries.BLOCK, id("minecraft:leaves"));
        assertArrayEquals(new int[]{2}, leaves.paletteFor(id("mod:maple"), tag -> tag.equals(maples) || tag.equals(all)).colors());
        assertArrayEquals(new int[]{1}, leaves.paletteFor(id("mod:oak"), tag -> tag.equals(all)).colors());
        assertArrayEquals(new int[]{3}, leaves.paletteFor(id("mod:own"), tag -> true).colors());
    }

    @Test
    void mistakesAreReportedAndLeftOut() {
        var problems = new ArrayList<String>();
        var leaves = SeasonalLeaves.load(List.of(file("apack", """
                {"default": "missing",
                 "palettes": {"bad": {"colors": [["red", 1]]}, "heavy": {"mix": 2, "colors": [["#FF0000", 1]]},
                              "zero": {"colors": [["#FF0000", 0]]}, "ok": {"colors": [["#00FF00", 3]]}},
                 "leaves": {"mod:a": "nowhere", "mod:b": 5},
                 "extra": true}""")), problems::add);
        assertEquals(Set.of("ok"), leaves.palettes().keySet());
        assertTrue(problems.stream().anyMatch(p -> p.contains("palette 'bad'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("palette 'heavy'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("palette 'zero'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("'mod:b'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("unknown key 'extra'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("'nowhere'")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("default palette 'missing'")), problems.toString());
        // With no usable default, leaves fall back to an oak's colors
        assertEquals(SeasonalLeaves.FALLBACK, leaves.paletteFor(id("mod:a"), tag -> false));
    }

    @Test
    void palettesPickByWeight() {
        var palette = new LeafPalette(new int[]{1, 2}, new int[]{3, 1}, 0F);
        int ones = 0;
        for (long i = 0; i < 4000; i++)
            if (palette.pick(LeafPatches.block((int) i, 0, 0)) == 1)
                ones++;
        assertTrue(ones > 2800 && ones < 3200, "ones " + ones);
    }
}
