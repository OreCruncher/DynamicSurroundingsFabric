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
    public void aFunctionNamedWithoutItsParenthesesSaysSo() {
        // It suggested itself: "Unable to locate variable 'math.random' (did you mean 'math.random'?)"
        for (var script : List.of("math.random", "-math.random", "1 +\n math.random")) {
            var message = problem(engine(), script);
            assertTrue(message.contains("Unable to locate variable 'math.random': it is a function, called as 'math.random()'"), message);
            assertFalse(message.contains("did you mean"), message);
        }
    }

    @Test
    public void aVariableCalledSaysSo() {
        var message = problem(engine(), "weather.isRaining() && true");
        assertTrue(message.contains("Unable to locate function 'weather.isRaining': it is a variable, used without '()'"), message);
        assertFalse(message.contains("did you mean"), message);
    }

    @Test
    public void theNameItselfIsNoSuggestion() {
        assertEquals("", NameSuggestions.suggestion("Diurnal.IsDay", List.of("diurnal.isDay")));
        assertEquals(" (did you mean 'diurnal.isNight'?)",
                NameSuggestions.suggestion("diurnal.isNigh", List.of("diurnal.isNigh", "diurnal.isNight")));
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
