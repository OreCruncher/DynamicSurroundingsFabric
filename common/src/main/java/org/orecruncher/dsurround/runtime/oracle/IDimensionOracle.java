// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.oracle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public interface IDimensionOracle {
    /**
     * The client level for the dimension
     */
    ClientLevel level();
    /**
     * The resource location ID of the dimension
     */
    Identifier name();
    /**
     * The sea level configured for the dimension
     */
    int seaLevel();
    /**
     * Whether the dimension is considered always outside, like Nether.
     */
    boolean alwaysOutside();
    /**
     * The vertical Y level which is the threshold of outer space.
     */
    int getSpaceHeight();
    /**
     * The vertical Y level where clouds are expected to be
     */
    int getCloudHeight();
    /**
     * Indicates whether the compass should "wobble" making the bearing unreadable
     */
    boolean getCompassWobble();
    /**
     * Indicates if the dimension is natural like OVERWORLD
     */
    boolean natural();
    /**
     * Indicates whether the world is super flat
     */
    boolean isSuperFlat();

    /**
     * Whether the mod's particle rain, snow and dust storms are drawn here, in place of the dimension's own weather
     */
    boolean particleWeather();

    /**
     * Whether the wind blows here
     */
    boolean simulateWind();

    /**
     * Whether mist lies on the ground here, in the biomes given it
     */
    boolean groundFog();

    /**
     * Whether the mod's clouds are drawn here, in place of vanilla's
     */
    boolean dynamicClouds();

    /**
     * Whether world actors (dust devils and the like) appear here, in the biomes given them
     */
    boolean worldActors();

    /**
     * How strong the heat haze is everywhere here, 0 to 1 (the Nether's air wavers); 0 for none
     */
    float heatHaze();

    /**
     * Where the sun always is here for the mod's effects, in degrees, noon 0 (sunAngle in dimensions.json), for a
     * dimension whose sun never moves; null where the game's sun angle says
     */
    @Nullable Float sunAngle();

    /**
     * Whether the sun's halo and sun dogs show here (halos in dimensions.json): not under a sky with no sun drawn
     */
    boolean halos();
}
