// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.libraries.impl;

import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;
import org.orecruncher.dsurround.sound.SoundFactoryBuilder;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests a sound's category where no factory is configured for it (the guess from its ID), and that a sound standing
 * in for another (a remapped step) plays in the category of the one it replaces.
 */
public class SoundCategoryTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static SoundSource guess(String namespace, String path) {
        return SoundLibrary.estimateCategory(Identifier.fromNamespaceAndPath(namespace, path));
    }

    @Test
    void theModsFootstepsAreThePlayers() {
        assertEquals(SoundSource.PLAYERS, guess("dsurround", "footsteps.grass"));
        assertEquals(SoundSource.PLAYERS, guess("dsurround", "footsteps.rug"));
    }

    @Test
    void otherSoundsAreGuessedByTheirKind() {
        assertEquals(SoundSource.MUSIC, guess("dsurround_ex", "music.wintersong"));
        assertEquals(SoundSource.BLOCKS, guess("minecraft", "block.stone.break"));
        assertEquals(SoundSource.NEUTRAL, guess("minecraft", "entity.cow.step"));
        assertEquals(SoundSource.HOSTILE, guess("minecraft", "entity.zombie.ambient"));
        assertEquals(SoundSource.WEATHER, guess("minecraft", "weather.rain"));
        assertEquals(SoundSource.AMBIENT, guess("dsurround", "biome.forest"));
    }

    @Test
    void aStandInPlaysInTheCategoryItIsGiven() {
        // A remapped step: the factory's own category is Ambient, the step it replaces the player's
        var factory = SoundFactoryBuilder.create(SoundEvents.GRASS_STEP).build();
        assertEquals(SoundSource.AMBIENT, factory.createAtLocation(0D, 0D, 0D, 1F).getSource());
        assertEquals(SoundSource.PLAYERS, factory.createAtLocation(0D, 0D, 0D, 1F, SoundSource.PLAYERS).getSource());
        assertEquals(SoundSource.HOSTILE, factory.createAtLocation(0D, 0D, 0D, 1F, SoundSource.HOSTILE).getSource());
    }
}
