// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.config.biome.biometraits.BiomeTraits;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

public enum SyntheticBiome {
    // Used to represent a value that is not the others.  Will not show up in
    // the lookup map.
    NONE("none"),
    INSIDE("inside", BiomeTrait.INSIDE),
    UNDERGROUND("underground", BiomeTrait.UNDERGROUND),
    PLAYER("player", BiomeTrait.PLAYER),
    VILLAGE("village", BiomeTrait.VILLAGE),
    CLOUDS("clouds", BiomeTrait.CLOUDS),
    SPACE("space", BiomeTrait.SPACE),
    UNDER_WATER("under_water", BiomeTrait.UNDER_WATER, BiomeTrait.AQUATIC),
    UNDER_RIVER("under_river", BiomeTrait.UNDER_RIVER, BiomeTrait.AQUATIC),
    UNDER_OCEAN("under_ocean", BiomeTrait.UNDER_OCEAN, BiomeTrait.OCEAN),
    UNDER_DEEP_OCEAN("under_deep_ocean", BiomeTrait.UNDER_OCEAN, BiomeTrait.DEEP_OCEAN);

    @Lifetime(Lifetime.Scope.GAME)
    private static final Map<String, SyntheticBiome> lookup = new HashMap<>();

    static {
        for (var e : SyntheticBiome.values())
            if (e != NONE)
                lookup.put(e.getName(), e);
    }

    private final String name;
    private final Identifier id;
    private final BiomeTraits traits;

    SyntheticBiome(String name, BiomeTrait... traits) {
        this.name = name;
        this.id = Constants.asId(String.format("synthetic_biome/%s", name));
        traits = Arrays.copyOf(traits, traits.length + 1);
        traits[traits.length - 1] = BiomeTrait.SYNTHETIC;
        this.traits = BiomeTraits.of(traits);
    }

    @Nullable
    public static SyntheticBiome getByName(String name) {
        return lookup.get(name.toLowerCase(Locale.ROOT));
    }

    public String getName() {
        return this.name;
    }

    public Identifier getId() {
        return this.id;
    }

    public BiomeTraits getTraits() {
        return this.traits;
    }
}
