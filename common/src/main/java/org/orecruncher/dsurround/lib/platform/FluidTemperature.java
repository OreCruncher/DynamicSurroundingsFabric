// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * A fluid's temperature in kelvin, as the loader knows it: NeoForge's {@code FluidType.getTemperature()}, Fabric API's
 * {@code FluidVariantAttributes.getTemperature}. Both give water 300 and lava 1300, and a mod's fluid what its author
 * set, so a modded molten metal is known to be hot without being tagged. Each platform sets {@link #lookup} as it
 * starts; until then (and in tests) lava is 1300 and anything else 300.
 */
public final class FluidTemperature {

    /**
     * Water's, and what a fluid that sets none is given
     */
    public static final int WATER = 300;
    /**
     * Lava's
     */
    public static final int LAVA = 1300;

    private static ToIntFunction<Fluid> lookup = FluidTemperature::vanilla;

    private FluidTemperature() {
    }

    /**
     * Sets how a fluid's temperature is found: the platform's own, at start
     */
    public static void setLookup(ToIntFunction<Fluid> lookup) {
        FluidTemperature.lookup = Objects.requireNonNull(lookup);
    }

    /**
     * The fluid's temperature in kelvin. The flowing and source forms of a fluid are given the same.
     */
    public static int of(Fluid fluid) {
        return lookup.applyAsInt(fluid);
    }

    // Not by tag: tags aren't bound until a world is joined
    private static int vanilla(Fluid fluid) {
        return fluid.isSame(Fluids.LAVA) ? LAVA : WATER;
    }
}
