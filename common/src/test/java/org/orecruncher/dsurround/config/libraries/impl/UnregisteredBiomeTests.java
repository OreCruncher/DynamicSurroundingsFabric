// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.libraries.impl;

import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A biome the client's registry doesn't hold (#221): a mod can hand the level one of its own, and looking its id up
 * threw on every tick, crashing the game. The library builds it under {@link BiomeLibrary#UNREGISTERED} instead;
 * building a whole biome's info needs Architectury's access widening, which tests don't have, so only the lookup is
 * tested here.
 */
public class UnregisteredBiomeTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final Identifier PLAINS = Identifier.withDefaultNamespace("plains");

    private static Biome biome() {
        return new Biome.BiomeBuilder()
                .hasPrecipitation(true)
                .temperature(0.8F)
                .downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0).build())
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
    }

    // A registry holding one biome, as the client's would
    private static Optional<Registry<Biome>> registryOf(Biome registered) {
        var registry = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        registry.register(ResourceKey.create(Registries.BIOME, PLAINS), registered, RegistrationInfo.BUILT_IN);
        return Optional.of(registry);
    }

    @Test
    void registeredBiomeHasItsId() {
        var biome = biome();
        assertEquals(Optional.of(PLAINS), BiomeLibrary.registeredId(registryOf(biome), biome));
    }

    @Test
    void biomeTheRegistryDoesntHoldHasNoId() {
        // Biome has no equals: an equal copy of a registered biome isn't it
        assertTrue(BiomeLibrary.registeredId(registryOf(biome()), biome()).isEmpty());
    }

    @Test
    void noRegistryGivesNoId() {
        assertTrue(BiomeLibrary.registeredId(Optional.empty(), biome()).isEmpty());
    }
}
