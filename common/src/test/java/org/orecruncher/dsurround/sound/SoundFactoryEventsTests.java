// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every sound event of ours a shipped sound factory names is in our sounds.json. One that isn't plays nothing, with
 * nothing in the log to say so: toolbar.shield.swing named item.shield.swing from 1.21.1 to 5.4.0.
 */
public class SoundFactoryEventsTests {

    private static JsonElement parse(String path) {
        try (var in = SoundFactoryEventsTests.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in, path), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void everyFactoryEventOfOursIsInSoundsJson() {
        JsonObject sounds = parse("/assets/dsurround/sounds.json").getAsJsonObject();
        var missing = new TreeSet<String>();
        for (var factory : parse("/assets/dsurround/dsconfigs/sound_factories.json").getAsJsonArray()) {
            var event = factory.getAsJsonObject().get("soundEvent").getAsString();
            if (event.startsWith("dsurround:") && !sounds.has(event.substring("dsurround:".length())))
                missing.add(factory.getAsJsonObject().get("location").getAsString() + " -> " + event);
        }
        assertTrue(missing.isEmpty(), "factories naming sounds not in sounds.json: " + missing);
    }
}
