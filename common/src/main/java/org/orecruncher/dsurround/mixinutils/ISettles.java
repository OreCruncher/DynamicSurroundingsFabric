// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixinutils;

/**
 * A falling leaf of the game's ({@code ParticleTags.SETTLES}) that settles where it lands and floats on water, handed
 * over to the mod's wind blown debris there rather than vanishing. Marked as the particle engine makes it.
 */
public interface ISettles {
    /**
     * Has the leaf settle where it lands
     *
     * @param exposure from {@code Shelter.exposure}, where it was made: above 0
     */
    void dsurround$settle(float exposure);
}
