// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.Configuration;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the Biomes and Animals category volumes against the shipped configuration: every sound biomes.json plays is in
 * one of them (the player's own sounds aside, which play on the Players slider), the calls are animals and the beds
 * biomes; and the scale a category's volume gives a tagged sound.
 */
public class VolumeCategoriesTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject object(String path) {
        return parse(path).getAsJsonObject();
    }

    private static com.google.gson.JsonElement parse(String path) {
        try (var in = VolumeCategoriesTests.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in, path), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // Each sound biomes.json plays, by the type it plays it as: loop, mood or addition
    private static Map<String, String> biomeSounds() {
        var result = new HashMap<String, String>();
        for (var rule : parse("/assets/dsurround/dsconfigs/biomes.json").getAsJsonArray()) {
            var acoustics = rule.getAsJsonObject().get("acoustics");
            if (acoustics == null)
                continue;
            for (var acoustic : (JsonArray) acoustics) {
                var entry = acoustic.getAsJsonObject();
                var type = entry.has("type") ? entry.get("type").getAsString() : "loop";
                result.put(entry.get("factory").getAsString(), type);
            }
        }
        return result;
    }

    private static String categoryOf(JsonObject sounds, String sound) {
        var entry = sounds.getAsJsonObject(sound);
        assertNotNull(entry, "not in sounds.json: " + sound);
        var category = entry.get("ds_volume_category");
        return category == null ? null : category.getAsString();
    }

    @Test
    void everyBiomeSoundIsInACategory() {
        var sounds = object("/assets/dsurround/sounds.json");
        var missing = new TreeSet<String>();
        for (var entry : biomeSounds().entrySet()) {
            var sound = entry.getKey();
            if (sound.startsWith("player."))
                continue;
            var category = categoryOf(sounds, sound);
            if (category == null)
                missing.add(sound);
        }
        assertTrue(missing.isEmpty(), "biome sounds with no ds_volume_category: " + missing);
    }

    @Test
    void callsAreAnimalsAndTheRestBiomes() {
        var sounds = object("/assets/dsurround/sounds.json");
        for (var sound : new String[]{"bird", "owl", "wolf", "coyote", "seagulls", "whale", "woodpecker"})
            assertEquals("animals", categoryOf(sounds, sound), sound);
        for (var sound : new String[]{"biome.forest", "biome.ocean", "biome.wind", "biome.crickets", "biome.village.rooster", "rockfall", "monstergrowl"})
            assertEquals("biomes", categoryOf(sounds, sound), sound);
        // Every loop and addition is a bed, so biomes
        var wrong = new TreeSet<String>();
        for (var entry : biomeSounds().entrySet())
            if (!entry.getKey().startsWith("player.") && !entry.getValue().equals("mood") && !"biomes".equals(categoryOf(sounds, entry.getKey())))
                wrong.add(entry.getKey());
        assertTrue(wrong.isEmpty(), "loops and additions not in biomes: " + wrong);
    }

    @Test
    void everyBlockSoundIsInACategory() {
        // What blocks.json plays, through the factory each names (or the sound itself), and the waterfalls: Block
        // Ambience, but for the frogs, which are animals
        var sounds = object("/assets/dsurround/sounds.json");
        var factories = new HashMap<String, String>();
        for (var factory : parse("/assets/dsurround/dsconfigs/sound_factories.json").getAsJsonArray()) {
            var entry = factory.getAsJsonObject();
            if (entry.has("location"))
                factories.put(entry.get("location").getAsString(), entry.get("soundEvent").getAsString());
        }
        var played = new TreeSet<String>();
        for (var rule : parse("/assets/dsurround/dsconfigs/blocks.json").getAsJsonArray()) {
            var acoustics = rule.getAsJsonObject().get("acoustics");
            if (acoustics == null)
                continue;
            for (var acoustic : (JsonArray) acoustics) {
                var name = acoustic.getAsJsonObject().get("factory").getAsString();
                var id = name.contains(":") ? name : "dsurround:" + name;
                played.add(factories.getOrDefault(id, id));
            }
        }
        for (int i = 1; i <= 5; i++)
            played.add("dsurround:waterfall." + i);
        var missing = new TreeSet<String>();
        for (var sound : played) {
            assertTrue(sound.startsWith("dsurround:"), sound);
            var category = categoryOf(sounds, sound.substring("dsurround:".length()));
            if (category == null)
                missing.add(sound);
            else if (sound.contains("lilypad"))
                assertEquals("animals", category, sound);
            else
                assertEquals("block_ambience", category, sound);
        }
        assertTrue(missing.isEmpty(), "block sounds with no ds_volume_category: " + missing);
    }

    @Test
    void thePlayersOwnSoundsPlayOnThePlayersSlider() {
        var sounds = object("/assets/dsurround/sounds.json");
        var categories = new HashMap<String, String>();
        for (var factory : parse("/assets/dsurround/dsconfigs/sound_factories.json").getAsJsonArray()) {
            var entry = factory.getAsJsonObject();
            if (entry.has("location") && entry.has("category"))
                categories.put(entry.get("location").getAsString(), entry.get("category").getAsString());
        }
        for (var entry : biomeSounds().keySet()) {
            if (!entry.startsWith("player."))
                continue;
            assertEquals("PLAYER", categories.get("dsurround:" + entry), entry);
            assertNull(categoryOf(sounds, entry), entry);
        }
    }

    private static SimpleSoundInstance play(SoundEvent event) {
        return new SimpleSoundInstance(event, SoundSource.AMBIENT, 1F, 1F, RandomSource.create(1), 0D, 0D, 0D);
    }

    @Test
    void aCategorysVolumeScalesItsTaggedSounds() {
        var forest = Identifier.fromNamespaceAndPath("dsurround", "biome.forest");
        var owl = Identifier.fromNamespaceAndPath("dsurround", "owl");
        VolumeCategories.rebuild(Map.of(forest, VolumeCategory.BIOMES, owl, VolumeCategory.ANIMALS));
        try {
            var volumes = new Configuration.CategoryVolumes();
            var forestSound = play(SoundEvent.createVariableRangeEvent(forest));
            var owlSound = play(SoundEvent.createVariableRangeEvent(owl));
            var other = play(SoundEvents.STONE_BREAK);
            assertEquals(1F, VolumeCategories.scale(forestSound, volumes));
            volumes.biomes = 50;
            volumes.animals = 300;
            assertEquals(0.5F, VolumeCategories.scale(forestSound, volumes), 1.0E-6F);
            assertEquals(3F, VolumeCategories.scale(owlSound, volumes), 1.0E-6F);
            assertEquals(1F, VolumeCategories.scale(other, volumes));
            assertEquals(VolumeCategory.BIOMES, VolumeCategories.of(forestSound));
            assertNull(VolumeCategories.of(other));
            // By id, as the sound settings screen asks: tagged, an untagged mob step, and none
            assertEquals(VolumeCategory.ANIMALS, VolumeCategories.of(owl));
            assertEquals(VolumeCategory.FOOTSTEPS, VolumeCategories.of(Identifier.withDefaultNamespace("entity.zombie.step")));
            assertNull(VolumeCategories.of(SoundEvents.STONE_BREAK.location()));
        } finally {
            VolumeCategories.rebuild(Map.of());
        }
    }

    @Test
    void aSoundInACategoryTurnedOffIsntPlayedAtAll() {
        var forest = Identifier.fromNamespaceAndPath("dsurround", "biome.forest");
        var owl = Identifier.fromNamespaceAndPath("dsurround", "owl");
        VolumeCategories.rebuild(Map.of(forest, VolumeCategory.BIOMES, owl, VolumeCategory.ANIMALS));
        try {
            var volumes = new Configuration.CategoryVolumes();
            var forestFactory = SoundFactoryBuilder.create(SoundEvent.createVariableRangeEvent(forest)).build();
            var owlFactory = SoundFactoryBuilder.create(SoundEvent.createVariableRangeEvent(owl)).build();
            var untagged = SoundFactoryBuilder.create(SoundEvents.STONE_BREAK).build();
            assertFalse(VolumeCategories.isSilenced(forestFactory, volumes));
            volumes.biomes = 0;
            assertTrue(VolumeCategories.isSilenced(forestFactory, volumes));
            assertFalse(VolumeCategories.isSilenced(owlFactory, volumes));
            assertFalse(VolumeCategories.isSilenced(untagged, volumes));
            // Turned down but not off still plays
            volumes.biomes = 1;
            assertFalse(VolumeCategories.isSilenced(forestFactory, volumes));
        } finally {
            VolumeCategories.rebuild(Map.of());
        }
    }

    @Test
    void diagnosticsNameASoundsCategoryBesideItsSource() {
        var forest = Identifier.fromNamespaceAndPath("dsurround", "biome.forest");
        VolumeCategories.rebuild(Map.of(forest, VolumeCategory.BIOMES));
        try {
            assertEquals("ambient/biomes", VolumeCategories.sourceName(play(SoundEvent.createVariableRangeEvent(forest))));
            assertEquals("ambient", VolumeCategories.sourceName(play(SoundEvents.STONE_BREAK)));
        } finally {
            VolumeCategories.rebuild(Map.of());
        }
    }
}
