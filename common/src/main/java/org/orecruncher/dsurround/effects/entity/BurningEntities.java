// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.entity;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.orecruncher.dsurround.lib.Lifetime;

/**
 * The entities whose fire {@link BurningEffect} draws, by id, so vanilla's fire sheets are left off for them and only
 * them (the render hook in {@code MixinEntityRenderer} asks). Everyone else, past the effect range for
 * instance, keeps vanilla's. Client thread only: effects tick and entities render there.
 */
public final class BurningEntities {

    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "burning entities in effect range; each removed as its burning effect deactivates: EntityEffectLibrary's cleanCache (each tick, for entities no longer ticked) and clearCache (as the level ends, and at disconnect)")
    private static final IntOpenHashSet IDS = new IntOpenHashSet();

    private BurningEntities() {
    }

    static void add(int entityId) {
        IDS.add(entityId);
    }

    static void remove(int entityId) {
        IDS.remove(entityId);
    }

    /**
     * Whether the mod draws this entity's fire in place of vanilla's
     */
    public static boolean drawsFireOf(int entityId) {
        return !IDS.isEmpty() && IDS.contains(entityId);
    }

    /**
     * How many entities' fire the mod draws, for diagnostics
     */
    public static int count() {
        return IDS.size();
    }
}
