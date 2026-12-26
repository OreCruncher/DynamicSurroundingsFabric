// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting.engine;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A float from the game reads as the decimal it shows as, so a script's threshold written as the game's value holds:
 * widened, 0.95F (a jungle's temperature) was 0.949999988, below 0.95
 */
public class GameFloatTests {

    private static Object eval(ScriptEngine engine, String script) {
        return engine.compile(script).eval();
    }

    private static ScriptEngine engine() {
        var engine = new ScriptEngine();
        engine.property("biome.getTemperature", () -> 0.95F);
        engine.property("biome.getRainfall", () -> 0.4F);
        engine.property("weather.getRainIntensity", () -> 0.6F);
        engine.defineVariable("weather.windSpeed", () -> 0.1F);
        return engine;
    }

    @Test
    public void aGameValueMeetsTheThresholdWrittenAsIt() {
        var engine = engine();
        assertEquals(true, eval(engine, "biome.getTemperature() >= 0.95"));
        assertEquals(true, eval(engine, "biome.getRainfall() <= 0.4"));
        assertEquals(false, eval(engine, "biome.getRainfall() > 0.4"));
        assertEquals(true, eval(engine, "weather.getRainIntensity() == 0.6"));
        assertEquals(true, eval(engine, "lib.isBetween(biome.getTemperature(), 0.95, 1.0)"));
        assertEquals(true, eval(engine, "weather.windSpeed <= 0.1"));
        assertEquals(0.95D, eval(engine, "biome.getTemperature()"));
        assertEquals("t 0.95", eval(engine, "'t ' + biome.getTemperature()"));
    }

    @Test
    public void theDecimalIsFloatToStringsWithoutTheText() {
        // Every decimal of up to 4 places from -64 to 64, and the game's usual values
        for (int places = 0; places <= 4; places++) {
            double scale = Math.pow(10, places);
            for (long k = -64L * (long) scale; k <= 64L * (long) scale; k++) {
                float value = (float) (k / scale);
                assertEquals(Double.parseDouble(Float.toString(value)), ScriptHelpers.decimalOf(value), Float.toString(value));
            }
        }
        // Floats of any bits, the game's sizes and well past them (the table of powers reaches 1e-12 to 1e27)
        var random = new Random(26);
        for (int i = 0; i < 2_000_000; i++) {
            float value = Float.intBitsToFloat(random.nextInt());
            if (!Float.isFinite(value) || Math.abs(value) < 1e-12F || Math.abs(value) > 1e20F)
                continue;
            assertEquals(Double.parseDouble(Float.toString(value)), ScriptHelpers.decimalOf(value), Float.toString(value));
        }
    }

    @Test
    public void theEdgesStayAsTheyAre() {
        assertEquals(0D, ScriptHelpers.decimalOf(0F));
        assertEquals(Double.POSITIVE_INFINITY, ScriptHelpers.decimalOf(Float.POSITIVE_INFINITY));
        assertTrue(Double.isNaN(ScriptHelpers.decimalOf(Float.NaN)));
        assertEquals(9.87E-4D, ScriptHelpers.decimalOf(9.87E-4F), "a float coarser than 7 digits: its shortest decimal");
        assertEquals((double) Float.MAX_VALUE, ScriptHelpers.decimalOf(Float.MAX_VALUE), "past the powers: widened");
        // Not a float: as it is
        assertSame(Boolean.TRUE, ScriptHelpers.fromGame(Boolean.TRUE));
        var number = Double.valueOf(0.95F);
        assertSame(number, ScriptHelpers.fromGame(number));
    }
}
