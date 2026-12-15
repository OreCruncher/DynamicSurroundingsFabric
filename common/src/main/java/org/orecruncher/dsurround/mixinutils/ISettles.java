// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixinutils;

/**
 * A falling leaf ({@code ParticleTags.SETTLES}: the game's, or a mod's whose tick is like the game's) that settles where
 * it lands and floats on water, handed over to the mod's wind blown debris there rather than vanishing. Every particle
 * can be (MixinParticle); only quad particles, which have a sprite, are marked, as the particle engine makes them.
 */
public interface ISettles {
    /**
     * Has the leaf settle where it lands
     *
     * @param exposure from {@code Shelter.exposure}, where it was made: above 0
     */
    void dsurround$settle(float exposure);
}
