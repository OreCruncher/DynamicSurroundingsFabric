// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting.engine;

import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.lib.scripting.ConstantVariable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * An unknown name's error suggests the nearest known one, as OreLib's engines do: a misspelled condition says what was
 * meant
 */
public class NameSuggestionTests {

    private static String problem(ScriptEngine engine, String script) {
        return assertThrows(ScriptException.class, () -> engine.compile(script)).getMessage();
    }

    private static ScriptEngine engine() {
        var engine = new ScriptEngine();
        engine.defineVariable("diurnal.isDay", () -> true);
        engine.defineVariable("weather.isRaining", () -> false);
        return engine;
    }

    @Test
    public void aMisspelledNameSuggestsTheNearest() {
        var engine = engine();
        assertTrue(problem(engine, "diurnal.isDayy").contains("(did you mean 'diurnal.isDay'?)"));
        assertTrue(problem(engine, "diurnal.isDayy()").contains("(did you mean 'diurnal.isDay'?)"));
        assertTrue(problem(engine, "weather.isRainng && true").contains("(did you mean 'weather.isRaining'?)"));
    }

    @Test
    public void aMisspelledFunctionSuggestsTheNearest() {
        var message = problem(engine(), "math.sqr(4)");
        assertTrue(message.contains("Unable to locate function 'math.sqr' (did you mean 'math.sqrt'?)"), message);
        assertTrue(problem(engine(), "lib.isBetwen(1, 0, 2)").contains("(did you mean 'lib.isBetween'?)"));
    }

    @Test
    public void theConfigFilesNamesAreSuggestedToo() {
        var engine = engine();
        engine.define("def.SPOOKY_CHANCE", ConstantVariable.of(0.1D));
        assertTrue(problem(engine, "def.SPOOKY_CHANCES > 0").contains("(did you mean 'def.SPOOKY_CHANCE'?)"));
    }

    @Test
    public void nothingIsSuggestedForANameFarFromAny() {
        var message = problem(engine(), "player.isInside");
        assertFalse(message.contains("did you mean"), message);
        assertTrue(message.contains("Unable to locate variable 'player.isInside'"), message);
    }

    @Test
    public void suggestionsIgnoreCaseAndStayClose() {
        var known = List.of("diurnal.isDay", "diurnal.isNight");
        assertEquals(" (did you mean 'diurnal.isDay'?)", NameSuggestions.suggestion("DIURNAL.ISDAYY", known));
        // Within a quarter of the name's length in edits
        assertEquals("", NameSuggestions.suggestion("diurnal.isDawnn", List.of("diurnal.isNight")));
        assertEquals(1, NameSuggestions.distance("abc", "abd", 3));
    }
}
