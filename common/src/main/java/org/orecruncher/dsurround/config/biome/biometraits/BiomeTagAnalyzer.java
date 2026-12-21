// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.biome.biometraits;

import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.config.BiomeTrait;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.*;

/**
 * Generates biome traits for a biome based on the biome tags that have been applied by various asset packs.
 */
public final class BiomeTagAnalyzer implements IBiomeTraitAnalyzer {

    @Lifetime(Lifetime.Scope.GAME)
    private static final Map<TagKey<Biome>, BiomeTrait> tagToTraitMap = new HashMap<>();

    static {
        for (var entry : BiomeTrait.values())
            tagToTraitMap.put(entry.getBiomeTag(), entry);
    }

    private final ITagLibrary tagLibrary;

    public BiomeTagAnalyzer(ITagLibrary tagLibrary) {
        this.tagLibrary = tagLibrary;
    }

    @Override
    public String name() {
        return "BiomeTagAnalyzer";
    }

    @Override
    public void analyze(@NotNull BiomeEvidence biome, @NotNull Set<BiomeTrait> resultCollection) {
        if (biome.biome() == null)
            return;
        // Have to do it this way so that the client side tagging has a chance.  When connecting to
        // vanilla servers, they will ONLY have the Minecraft tags, not the Fabric ones.
        for (var tagEntry : tagToTraitMap.entrySet())
            if (this.tagLibrary.is(tagEntry.getKey(), biome.biome()))
                resultCollection.add(tagEntry.getValue());
    }
}
