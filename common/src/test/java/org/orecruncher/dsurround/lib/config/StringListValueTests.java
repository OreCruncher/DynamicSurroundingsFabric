// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for a configuration's lists of names: how they are tidied, read, written and set by presets.
 */
public class StringListValueTests {

    public static class Choices implements IToggleChoices {
        @Override
        public List<Choice> choices() {
            return List.of(new Choice("a", Component.literal("A"), Component.literal("The first"), false));
        }

        @Override
        public Component noChoices() {
            return Component.literal("none");
        }
    }

    public static class ListConfig extends ConfigurationData {
        @Property
        @ToggleList(Choices.class)
        public List<String> names = List.of();

        @Property
        public List<String> plain = List.of("x");
    }

    public static class BadToggle extends ConfigurationData {
        @Property
        @ToggleList(Choices.class)
        public boolean flag = false;
    }

    private static ConfigElement.StringListValue property(String name) {
        return new ListConfig().getSpecification().stream()
                .filter(e -> e.fieldName().equals(name))
                .map(e -> (ConfigElement.StringListValue) e)
                .findFirst().orElseThrow();
    }

    @Test
    void aListOfStringsIsAListOfNames() {
        var names = property("names");
        assertEquals(List.of(), names.defaultValue());
        assertEquals(Choices.class, names.toggleChoices().orElseThrow());
        assertTrue(property("plain").toggleChoices().isEmpty());
        assertEquals(List.of("x"), property("plain").defaultValue());
    }

    @Test
    void toggleListOnAnythingButAListIsRefused() {
        assertThrows(IllegalStateException.class, () -> ConfigProcessor.generateAccessors(BadToggle.class));
    }

    @Test
    void namesAreTidiedAsTheyAreSet() {
        var config = new ListConfig();
        property("names").setValue(config, Arrays.asList(" Beach_Waves ", "", null, "beach_waves", "fog", "  "));
        assertEquals(List.of("beach_waves", "fog"), config.names);
    }

    @Test
    void aTidyListIsLeftAsItIs() {
        var tidy = List.of("a", "b");
        assertSame(tidy, property("names").clamp(tidy));
    }

    @Test
    void repairTidiesAListReadFromTheFileAndFillsAMissingOne() {
        var config = new ListConfig();
        config.names = Arrays.asList("A", "a");
        config.plain = null;
        assertEquals(2, ConfigProcessor.repair(config.getSpecification(), config, "test"));
        assertEquals(List.of("a"), config.names);
        assertEquals(List.of("x"), config.plain);
    }

    @Test
    void withPutsANameInOrTakesItOutAndKeepsTheRest() {
        var list = List.of("x", "a", "y");
        assertEquals(List.of("x", "y"), ConfigElement.StringListValue.with(list, "a", false));
        assertEquals(List.of("x", "y", "a"), ConfigElement.StringListValue.with(list, "a", true));
        assertEquals(List.of("x", "a", "y", "b"), ConfigElement.StringListValue.with(list, "b", true));
        assertEquals(list, ConfigElement.StringListValue.with(list, "b", false));
    }

    @Test
    void theFileHoldsAnArrayAndReadsBack() {
        var config = new ListConfig();
        config.names = List.of("beach_waves", "fog");
        var text = CommentedJson.write(config);
        var read = CommentedJson.read(new StringReader(text), ListConfig.class);
        assertNotNull(read);
        assertEquals(List.of("beach_waves", "fog"), read.names);
        assertEquals(List.of("x"), read.plain);
    }

    @Test
    void anEmptyListShowsAsNone() {
        var shown = property("names").displayValue(List.of());
        assertEquals("dsurround.config.value.none", ((net.minecraft.network.chat.contents.TranslatableContents) shown.getContents()).getKey());
        assertEquals("a, b", property("names").displayValue(List.of("a", "b")).getString());
    }

    @Test
    void aPresetReplacesTheWholeList() {
        var config = new ListConfig();
        config.names = List.of("old");
        var preset = new ConfigPreset("p", null, null, "features", false,
                Map.of("names", JsonParser.parseString("[\"Beach_Waves\", \"fog\"]")));
        assertEquals(List.of(), preset.apply(config));
        assertEquals(List.of("beach_waves", "fog"), config.names);
    }

    @Test
    void aPresetListMustBeAnArrayOfText() {
        var names = property("names");
        assertNull(ConfigPreset.convert(names, JsonParser.parseString("\"beach_waves\"")));
        assertNull(ConfigPreset.convert(names, JsonParser.parseString("[\"a\", 1]")));
        assertNull(ConfigPreset.convert(names, JsonParser.parseString("[\"a\", {}]")));
        assertEquals(List.of(), ConfigPreset.convert(names, JsonParser.parseString("[]")));
    }

    @Test
    void currentValuesWriteTheListAsAnArray() {
        var config = new ListConfig();
        config.names = List.of("a", "b");
        var preset = new ConfigPreset("p", null, null, "features", false, Map.of("names", new JsonArray()));
        var current = preset.current(config);
        assertEquals(JsonParser.parseString("[\"a\", \"b\"]"), current.values().get("names"));
        // Applying it puts the list back
        config.names = List.of();
        current.apply(config);
        assertEquals(List.of("a", "b"), config.names);
    }
}
