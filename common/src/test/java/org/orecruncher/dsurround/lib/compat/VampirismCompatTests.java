// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.compat;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Telling Vampirism's vampire faction from what its Faction API hands back (DynamicSurroundings2 #46)
 */
class VampirismCompatTests {

    // The Faction API's factions sit in a registry of its own; a stand-alone holder carries only its key
    private static final ResourceKey<Registry<Object>> FACTIONS = ResourceKey.createRegistryKey(Identifier.parse("factionapi:faction"));

    private static Holder<?> faction(String id) {
        return Holder.Reference.createStandAlone(new HolderOwner<>() {
        }, ResourceKey.create(FACTIONS, Identifier.parse(id)));
    }

    @Test
    void theVampireFactionIsAVampire() {
        assertTrue(VampirismCompat.isVampireFaction(faction("vampirism:vampire")));
    }

    @Test
    void huntersNoFactionAndOddAnswersAreNot() {
        assertFalse(VampirismCompat.isVampireFaction(faction("vampirism:hunter")));
        assertFalse(VampirismCompat.isVampireFaction(null));
        assertFalse(VampirismCompat.isVampireFaction("vampirism:vampire"));
    }
}
