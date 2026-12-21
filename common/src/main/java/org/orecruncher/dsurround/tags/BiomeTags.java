// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.tags;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.orecruncher.dsurround.Constants;
import org.orecruncher.dsurround.config.BiomeTrait;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;

/**
 * The mod's biome tags, cached with its other tags when tags load (see {@link ModTags}): one for each biome trait
 * ("is_" and the trait's name), and a few finer ones that aren't traits.
 */
public class BiomeTags {

    // Biome tags that aren't traits, for configuration and resource packs to use
    @Lifetime(Lifetime.Scope.GAME)
    private static final List<String> FINER = List.of("is_mountain_peak", "is_mountain_slope", "is_tree_jungle", "is_tree_savanna");

    @Lifetime(Lifetime.Scope.GAME)
    static final Collection<TagKey<Biome>> TAGS = new HashSet<>();

    /**
     * Biomes whose grass and leaves keep their colors all year under simulated seasons, whatever their temperature
     */
    public static final TagKey<Biome> NO_SEASONAL_TINT = TagKey.create(Registries.BIOME, Constants.asId("no_seasonal_tint"));

    static {
        for (var trait : BiomeTrait.values())
            TAGS.add(trait.getBiomeTag());
        for (var name : FINER)
            TAGS.add(TagKey.create(Registries.BIOME, Constants.asId(name)));
        TAGS.add(NO_SEASONAL_TINT);
    }
}
