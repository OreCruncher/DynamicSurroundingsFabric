// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.Configuration;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.orecruncher.dsurround.config.data.SoundMetadataConfig;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests which sounds the Footsteps volume reaches: block and mob step sounds and the mod's footstep sounds, not
 * landing, jumping, breaking or equipping; and the scale it gives them.
 */
public class FootstepSoundsTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // What the shipped sounds.json puts among the footsteps
    private static final Set<Identifier> TAGGED = taggedFootsteps();

    @BeforeAll
    static void gatherSteps() {
        FootstepSounds.rebuild(TAGGED);
    }

    private static Set<Identifier> taggedFootsteps() {
        try (var in = FootstepSoundsTests.class.getResourceAsStream("/assets/dsurround/sounds.json")) {
            var json = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)).getAsJsonObject();
            var result = new HashSet<Identifier>();
            for (var entry : json.entrySet()) {
                var config = SoundMetadataConfig.CODEC.parse(JsonOps.INSTANCE, entry.getValue()).getOrThrow();
                if (config.volumeCategory().map(VolumeCategory::byName).orElse(null) == VolumeCategory.FOOTSTEPS)
                    result.add(Identifier.fromNamespaceAndPath("dsurround", entry.getKey()));
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean isStep(Identifier id) {
        return FootstepSounds.isStep(id, FootstepSounds.steps());
    }

    private static Identifier mc(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    @Test
    void everyBlockStepSoundIsAFootstep() {
        var steps = FootstepSounds.steps();
        assertTrue(steps.size() > 50, "block step sounds: " + steps.size());
        assertTrue(isStep(SoundEvents.STONE_STEP.location()));
        assertTrue(isStep(SoundEvents.GRASS_STEP.location()));
        assertTrue(isStep(SoundEvents.WOOL_STEP.location()));
        assertTrue(isStep(SoundEvents.AMETHYST_BLOCK_STEP.location()));
    }

    @Test
    void mobStepSoundsAreFootsteps() {
        assertTrue(isStep(mc("entity.zombie.step")));
        assertTrue(isStep(mc("entity.spider.step")));
        assertTrue(isStep(mc("entity.horse.step_wood")));
        // Any namespace: a mod's mob
        assertTrue(isStep(Identifier.fromNamespaceAndPath("somemod", "entity.golem.step")));
    }

    @Test
    void everyOneOfTheModsFootstepSoundsIsTagged() {
        // Every footsteps.* sound in the shipped sounds.json says it is a footstep, and nothing else does
        var json = new HashSet<String>();
        try (var in = FootstepSoundsTests.class.getResourceAsStream("/assets/dsurround/sounds.json")) {
            JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8))
                    .getAsJsonObject().keySet().stream().filter(k -> k.startsWith("footsteps.")).forEach(json::add);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        assertFalse(json.isEmpty());
        var tagged = new HashSet<String>();
        TAGGED.forEach(id -> tagged.add(id.getPath()));
        assertEquals(json, tagged);
    }

    @Test
    void theModsTaggedSoundsAreFootsteps() {
        assertTrue(isStep(Identifier.fromNamespaceAndPath("dsurround", "footsteps.grass")));
        assertTrue(isStep(Identifier.fromNamespaceAndPath("dsurround", "footsteps.brush_through")));
        assertFalse(isStep(Identifier.fromNamespaceAndPath("dsurround", "player.jump")));
        // A sound counts by its tag, not its name
        assertFalse(isStep(Identifier.fromNamespaceAndPath("somemod", "footsteps.grass")));
    }

    @Test
    void volumeCategoriesAreFoundByNameIgnoringCase() {
        assertEquals(VolumeCategory.FOOTSTEPS, VolumeCategory.byName("footsteps"));
        assertEquals(VolumeCategory.FOOTSTEPS, VolumeCategory.byName("Footsteps"));
        assertEquals(VolumeCategory.BIOMES, VolumeCategory.byName("Biomes"));
        assertNull(VolumeCategory.byName("weather"));
    }

    @Test
    void landingBreakingAndEquippingArent() {
        assertFalse(isStep(SoundEvents.STONE_BREAK.location()));
        assertFalse(isStep(SoundEvents.STONE_FALL.location()));
        assertFalse(isStep(SoundEvents.GENERIC_BIG_FALL.location()));
        assertFalse(isStep(mc("entity.player.small_fall")));
        assertFalse(isStep(mc("item.armor.equip_iron")));
        assertFalse(isStep(mc("entity.zombie.ambient")));
        assertFalse(isStep(mc("entity.horse.gallop")));
    }

    @Test
    void noBlockStepIsAlsoABreakOrPlaceSound() {
        // A step sound shared with breaking would turn breaking down with the steps
        assertFalse(isStep(SoundEvents.WOOD_BREAK.location()));
        assertFalse(isStep(SoundEvents.WOOD_PLACE.location()));
        assertFalse(FootstepSounds.steps().contains(SoundEvents.GRAVEL_BREAK.location()));
    }

    private static SimpleSoundInstance play(net.minecraft.sounds.SoundEvent event) {
        return new SimpleSoundInstance(event, SoundSource.PLAYERS, 0.15F, 1F, RandomSource.create(1), 0D, 0D, 0D);
    }

    @Test
    void theFootstepsVolumeScalesStepsAndNothingElse() {
        var volumes = new Configuration.CategoryVolumes();
        var step = play(SoundEvents.STONE_STEP);
        var breaking = play(SoundEvents.STONE_BREAK);
        assertEquals(1F, VolumeCategories.scale(step, volumes));
        volumes.footsteps = 250;
        assertEquals(2.5F, VolumeCategories.scale(step, volumes), 1.0E-6F);
        assertEquals(1F, VolumeCategories.scale(breaking, volumes));
        volumes.footsteps = 0;
        assertEquals(0F, VolumeCategories.scale(step, volumes));
        // An accent the mod played counts whatever its sound (armor accents play equip sounds)
        var accent = play(SoundEvents.ARMOR_EQUIP_IRON.value());
        assertEquals(1F, VolumeCategories.scale(accent, volumes));
        FootstepSounds.markStep(accent);
        assertEquals(0F, VolumeCategories.scale(accent, volumes));
    }

    @Test
    void theFootstepsVolumeScalesOnlyAtOtherThanAHundred() {
        var volumes = new Configuration.CategoryVolumes();
        assertEquals(100, volumes.footsteps);
        assertTrue(FootstepSounds.audible(volumes));
        volumes.footsteps = 0;
        assertFalse(FootstepSounds.audible(volumes));
    }
}
