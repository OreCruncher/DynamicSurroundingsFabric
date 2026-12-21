// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.tags;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Collection;
import java.util.HashSet;

public class ParticleTags {

    @Lifetime(Lifetime.Scope.GAME)
    static final Collection<TagKey<ParticleType<?>>> TAGS = new HashSet<>();

    /**
     * Particles of other mods and vanilla that drift with the wind: smoke, ash, leaves. The mod's own particles
     * handle the wind themselves, so are never listed.
     */
    public static final TagKey<ParticleType<?>> WIND_BLOWN = of("wind_blown");

    /**
     * Falling leaves that settle where they land, float on water, and are picked up by the wind again, as wind blown
     * debris: only the game's falling particles (FallingParticle) can be
     */
    public static final TagKey<ParticleType<?>> SETTLES = of("settles");

    private static TagKey<ParticleType<?>> of(String id) {
        var tagKey = TagKey.create(Registries.PARTICLE_TYPE, Constants.asId("effects/" + id));
        TAGS.add(tagKey);
        return tagKey;
    }
}
