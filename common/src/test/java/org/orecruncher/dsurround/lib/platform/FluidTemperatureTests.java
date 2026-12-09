// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the fluid temperature a platform sets up, and the stand-in until it does
 */
public class FluidTemperatureTests {

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void withoutAPlatformLavaIsLavasAndTheRestWaters() {
        assertEquals(FluidTemperature.LAVA, FluidTemperature.of(Fluids.LAVA));
        assertEquals(FluidTemperature.LAVA, FluidTemperature.of(Fluids.FLOWING_LAVA));
        assertEquals(FluidTemperature.WATER, FluidTemperature.of(Fluids.WATER));
        assertEquals(FluidTemperature.WATER, FluidTemperature.of(Fluids.EMPTY));
    }
}
