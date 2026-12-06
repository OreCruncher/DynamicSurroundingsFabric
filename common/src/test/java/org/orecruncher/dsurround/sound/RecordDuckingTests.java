// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests ducking the mod's sounds for a record: how far by the record's distance, how it eases in and out, the gain
 * it gives, and which sounds it reaches.
 */
public class RecordDuckingTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final float EPSILON = 1.0E-5F;

    @AfterEach
    void clear() {
        RecordDucking.reset();
        VolumeCategories.rebuild(Map.of());
    }

    @Test
    void wholeNearARecordEasingToNoneAtItsRange() {
        assertEquals(1F, RecordDucking.target(0D));
        assertEquals(1F, RecordDucking.target(RecordDucking.NEAR));
        assertEquals(0.5F, RecordDucking.target((RecordDucking.NEAR + RecordDucking.FAR) / 2D), EPSILON);
        assertEquals(0F, RecordDucking.target(RecordDucking.FAR));
        assertEquals(0F, RecordDucking.target(200D));
    }

    @Test
    void aRecordTurnedDownDucksLessAndOneTurnedOffNotAtAll() {
        assertEquals(1F, RecordDucking.target(4D, 1F));
        assertEquals(0.5F, RecordDucking.target(4D, 0.5F), EPSILON);
        assertEquals(0F, RecordDucking.target(4D, 0F));
        // Both: half way out at half volume
        assertEquals(0.25F, RecordDucking.target((RecordDucking.NEAR + RecordDucking.FAR) / 2D, 0.5F), EPSILON);
        // A record turned off lets the ducking go
        RecordDucking.setAmount(1F);
        assertTrue(RecordDucking.tick(4D, 0F));
        assertEquals(1F - RecordDucking.OUT_STEP, RecordDucking.amount(), EPSILON);
    }

    @Test
    void itEasesInOverASecondAndOutOverThree() {
        float amount = 0F;
        int ticks = 0;
        while (amount < 1F) {
            amount = RecordDucking.step(amount, 1F);
            ticks++;
        }
        assertEquals(20, ticks);
        ticks = 0;
        while (amount > 0F) {
            amount = RecordDucking.step(amount, 0F);
            ticks++;
        }
        assertEquals(60, ticks, 1);
        // It stops at where it should be rather than passing it
        assertEquals(0.5F, RecordDucking.step(0.48F, 0.5F), EPSILON);
    }

    @Test
    void tickingWithNoRecordLetsItGo() {
        assertTrue(RecordDucking.tick(4D, 1F));
        assertEquals(RecordDucking.IN_STEP, RecordDucking.amount(), EPSILON);
        // Out more slowly than in
        assertTrue(RecordDucking.tick(-1D, 1F));
        assertEquals(RecordDucking.IN_STEP - RecordDucking.OUT_STEP, RecordDucking.amount(), EPSILON);
        for (int i = 0; i < 5; i++)
            RecordDucking.tick(-1D, 1F);
        assertEquals(0F, RecordDucking.amount(), EPSILON);
        assertFalse(RecordDucking.tick(-1D, 1F));
    }

    @Test
    void theGainFallsToTheConfiguredVolume() {
        assertEquals(1F, RecordDucking.gain(0F, 0.3F), EPSILON);
        assertEquals(0.3F, RecordDucking.gain(1F, 0.3F), EPSILON);
        assertEquals(0.65F, RecordDucking.gain(0.5F, 0.3F), EPSILON);
        assertEquals(1F, RecordDucking.gain(1F, 1F), EPSILON);
    }

    private static SimpleSoundInstance play(SoundEvent event, SoundSource source) {
        return new SimpleSoundInstance(event, source, 1F, 1F, RandomSource.create(1), 0D, 0D, 0D);
    }

    private static SoundEvent event(String path) {
        return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("dsurround", path));
    }

    @Test
    void itReachesTheModsAmbienceWeatherAndMusicOnly() {
        var forest = Identifier.fromNamespaceAndPath("dsurround", "biome.forest");
        var owl = Identifier.fromNamespaceAndPath("dsurround", "owl");
        VolumeCategories.rebuild(Map.of(forest, VolumeCategory.BIOMES, owl, VolumeCategory.ANIMALS));
        RecordDucking.setAmount(1F);

        assertEquals(0.3F, RecordDucking.scale(play(event("biome.forest"), SoundSource.AMBIENT), SoundSource.AMBIENT, true, 30), EPSILON);
        assertEquals(0.3F, RecordDucking.scale(play(event("owl"), SoundSource.AMBIENT), SoundSource.AMBIENT, true, 30), EPSILON);
        // The mod's weather, and the game's rain while the mod's storm sounds play it
        assertEquals(0.3F, RecordDucking.scale(play(event("thunder"), SoundSource.WEATHER), SoundSource.WEATHER, true, 30), EPSILON);
        assertEquals(0.3F, RecordDucking.scale(play(SoundEvents.WEATHER_RAIN, SoundSource.WEATHER), SoundSource.WEATHER, true, 30), EPSILON);
        assertEquals(1F, RecordDucking.scale(play(SoundEvents.WEATHER_RAIN, SoundSource.WEATHER), SoundSource.WEATHER, false, 30), EPSILON);
        // Music further: the volume's square
        assertEquals(0.09F, RecordDucking.scale(play(SoundEvents.WEATHER_RAIN, SoundSource.MUSIC), SoundSource.MUSIC, true, 30), EPSILON);
        // Not the record, footsteps, blocks or untagged ambience
        assertEquals(1F, RecordDucking.scale(play(SoundEvents.WEATHER_RAIN, SoundSource.RECORDS), SoundSource.RECORDS, true, 30), EPSILON);
        assertEquals(1F, RecordDucking.scale(play(SoundEvents.STONE_STEP, SoundSource.PLAYERS), SoundSource.PLAYERS, true, 30), EPSILON);
        assertEquals(1F, RecordDucking.scale(play(SoundEvents.STONE_BREAK, SoundSource.BLOCKS), SoundSource.BLOCKS, true, 30), EPSILON);
        assertEquals(1F, RecordDucking.scale(play(event("waterfall.0"), SoundSource.AMBIENT), SoundSource.AMBIENT, true, 30), EPSILON);
    }

    @Test
    void nothingDucksWithNoRecord() {
        assertEquals(1F, RecordDucking.scale(play(SoundEvents.WEATHER_RAIN, SoundSource.MUSIC), SoundSource.MUSIC, true, 30), EPSILON);
    }
}
