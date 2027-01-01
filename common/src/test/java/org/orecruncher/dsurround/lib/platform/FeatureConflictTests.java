// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the features that stand aside for other mods. The loader can't be asked in tests, so it is stood in for by
 * a set of the mods installed.
 */
public class FeatureConflictTests {

    @Test
    void particleWeatherStandsAsideForAnyWeatherMod() {
        assertEquals(List.of(KnownMod.PARTICLE_RAIN, KnownMod.SIMPLE_WEATHER, KnownMod.IMMERSIVE_VFX), FeatureConflict.PARTICLE_WEATHER.mods());
        assertEquals(Optional.of(KnownMod.SIMPLE_WEATHER),
                FeatureConflict.PARTICLE_WEATHER.blockingMod(Set.of(KnownMod.SIMPLE_WEATHER)::contains));
    }

    @Test
    void biomeTracksStandAsideForAmbientSoundsOnly() {
        assertEquals(List.of(KnownMod.AMBIENT_SOUNDS), FeatureConflict.BIOME_TRACKS.mods());
        // Its setting isn't marked off: the tracks still play where AmbientSounds is silent
        assertEquals(List.of(), FeatureConflict.BIOME_TRACKS.settings());
        assertEquals(Optional.of(KnownMod.AMBIENT_SOUNDS),
                FeatureConflict.BIOME_TRACKS.blockingMod(Set.of(KnownMod.AMBIENT_SOUNDS)::contains));
        assertEquals(Optional.empty(), FeatureConflict.BIOME_TRACKS.blockingMod(Set.of(KnownMod.SIMPLE_WEATHER)::contains));
    }

    @Test
    void ripplesStayWithSimpleWeather() {
        // Its drops splash as vanilla's do, so the mod's ripples still take their place
        assertEquals(Optional.empty(), FeatureConflict.RAIN_RIPPLES.blockingMod(Set.of(KnownMod.SIMPLE_WEATHER)::contains));
        assertEquals(Optional.of(KnownMod.PARTICLE_RAIN), FeatureConflict.RAIN_RIPPLES.blockingMod(Set.of(KnownMod.PARTICLE_RAIN)::contains));
    }

    @Test
    void theFirstInstalledModIsTheOneReported() {
        var both = Set.of(KnownMod.PARTICLE_RAIN, KnownMod.SIMPLE_WEATHER);
        assertEquals(Optional.of(KnownMod.PARTICLE_RAIN), FeatureConflict.PARTICLE_WEATHER.blockingMod(both::contains));
    }

    @Test
    void nothingIsBlockedWithoutItsMods() {
        for (var conflict : FeatureConflict.values())
            assertEquals(Optional.empty(), conflict.blockingMod(Set.<KnownMod>of()::contains), conflict::name);
    }

    @Test
    void everyFeatureAndDsconflictsMessageIsTranslated() throws Exception {
        try (var stream = FeatureConflictTests.class.getResourceAsStream("/assets/dsurround/lang/en_us.json")) {
            assertNotNull(stream);
            var lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var conflict : FeatureConflict.values())
                assertTrue(lang.has(conflict.translationKey()), conflict::name);
            for (var key : List.of("header", "entry", "none"))
                assertTrue(lang.has("dsurround.command.dsconflicts." + key), key);
        }
    }

    @Test
    void anOverrideNamesTheFeatureByItsId() {
        assertTrue(FeatureConflict.BEACH_WAVES.isListed(List.of("beach_waves")));
        assertFalse(FeatureConflict.BEACH_WAVES.isListed(List.of("rain_ripples")));
        assertTrue(FeatureConflict.FOOTSTEP_EFFECTS.isListed(List.of("footstep_effects")));
    }

    @Test
    void whatBothAtOnceWouldBreakCantBeOverridden() {
        var never = List.of(FeatureConflict.ENHANCED_SOUNDS, FeatureConflict.CLIENT_COMMANDS,
                FeatureConflict.SOFT_PARTICLES, FeatureConflict.SIMULATED_SEASONS);
        for (var conflict : FeatureConflict.values()) {
            assertEquals(never.contains(conflict), conflict.overriding() == FeatureConflict.Overriding.NEVER, conflict::name);
            if (never.contains(conflict))
                assertFalse(conflict.isListed(List.of(conflict.id())), conflict::name);
        }
    }

    @Test
    void theIdIsTheEndOfTheTranslationKeyAndFindsTheConflict() {
        for (var conflict : FeatureConflict.values()) {
            assertEquals(conflict.name().toLowerCase(java.util.Locale.ROOT), conflict.id());
            assertEquals("dsurround.conflict." + conflict.id(), conflict.translationKey());
            assertEquals(Optional.of(conflict), FeatureConflict.byId(conflict.id()));
        }
        assertEquals(Optional.empty(), FeatureConflict.byId("BEACH_WAVES"));
        assertEquals(Optional.empty(), FeatureConflict.byId("nothing"));
    }

    @Test
    void theOverrideTextsAreTranslated() throws Exception {
        try (var stream = FeatureConflictTests.class.getResourceAsStream("/assets/dsurround/lang/en_us.json")) {
            assertNotNull(stream);
            var lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var key : List.of("dsurround.conflict.override.tooltip", "dsurround.conflict.override.none",
                    "dsurround.config.compatibilityOptions.useOursAnyway", "dsurround.config.value.none",
                    "dsurround.command.dsconflicts.overridden", "dsurround.command.dsconflicts.restart",
                    "dsurround.command.dsconflicts.use_ours", "dsurround.command.dsconflicts.stand_aside",
                    "dsurround.command.dsconflicts.override.on", "dsurround.command.dsconflicts.override.off",
                    "dsurround.command.dsconflicts.override.unknown"))
                assertTrue(lang.has(key), key);
        }
    }

    @Test
    void theSettingsCommentNamesWhatFollowsARestartAndWhatCantBeOverridden() throws Exception {
        // It is the file's only word on them
        var comment = org.orecruncher.dsurround.Configuration.CompatibilityOptions.class.getField("useOursAnyway")
                .getAnnotation(org.orecruncher.dsurround.lib.config.Comment.class).value();
        for (var conflict : FeatureConflict.values())
            if (conflict.overriding() != FeatureConflict.Overriding.LIVE)
                assertTrue(comment.contains(conflict.id()), conflict::name);
    }

    @Test
    void everyFeatureHasAModAndADescription() {
        for (var conflict : FeatureConflict.values()) {
            assertFalse(conflict.mods().isEmpty(), conflict::name);
            assertFalse(conflict.feature().isBlank(), conflict::name);
        }
    }

    @Test
    void everySettingAConflictMarksIsABooleanInTheConfiguration() throws ReflectiveOperationException {
        for (var conflict : FeatureConflict.values())
            for (var path : conflict.settings()) {
                Class<?> type = org.orecruncher.dsurround.Configuration.class;
                var parts = path.split("\\.");
                for (int i = 0; i < parts.length; i++) {
                    var field = type.getField(parts[i]);
                    type = field.getType();
                    if (i == parts.length - 1)
                        assertEquals(boolean.class, type, conflict + ": " + path);
                }
            }
    }

    @Test
    void theConfigScreensConflictTextIsInEnUs() throws Exception {
        try (var stream = FeatureConflictTests.class.getResourceAsStream("/assets/dsurround/lang/en_us.json")) {
            var lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var key : List.of("dsurround.config.conflict.marker", "dsurround.config.tooltip.conflict",
                    "dsurround.config.tooltip.conflict.never", "dsurround.config.tooltip.conflict.overridden",
                    "dsurround.config.tooltip.conflict.overridden.restart", "dsurround.config.tooltip.conflict.restart"))
                assertTrue(lang.has(key), key);
        }
    }
}
