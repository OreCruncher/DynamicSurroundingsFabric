// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.fabric;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import org.orecruncher.dsurround.Client;
import org.orecruncher.dsurround.lib.platform.FluidTemperature;

/**
 * Implements the Fabric specific binding to initialize the mod
 */
public final class FabricMod {

    public static void initialize() {
        FluidTemperature.setLookup(FabricMod::temperature);
        Client.initialize();
    }

    /**
     * Fabric API's temperature for the fluid. A variant is only made of a source fluid, so a flowing one asks its
     * source's.
     */
    private static int temperature(Fluid fluid) {
        var source = fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
        return FluidVariantAttributes.getTemperature(FluidVariant.of(source));
    }

    public static void initializeClient() {
        Client.initializeClient();
    }
}
