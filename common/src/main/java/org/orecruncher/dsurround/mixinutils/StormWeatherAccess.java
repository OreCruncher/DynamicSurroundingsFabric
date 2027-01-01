// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixinutils;

import net.minecraft.world.attribute.WeatherAttributes;
import org.orecruncher.dsurround.runtime.weather.StormSky;

/**
 * The client level's weather as its environment attributes see it: the storm's strength (as much as falls, see
 * {@link MixinHelpers#fallingRainLevel}) in place of the world's rain level, and the thunder laid over it
 * ({@link StormSky#thunderLevel}). So the sky's, the fog's and the clouds' colors, the stars, the sunset's glow and the
 * lightmap follow the storm. Made by MixinEnvironmentAttributeSystem for a client level only; MixinWeatherAttributes
 * hands the sky light level the world's own (the spawning light the light level overlay predicts).
 *
 * @param world the world's own weather, as the game reads it
 */
public record StormWeatherAccess(WeatherAttributes.WeatherAccess world) implements WeatherAttributes.WeatherAccess {

    @Override
    public float rainLevel() {
        return MixinHelpers.fallingRainLevel(this.world.rainLevel());
    }

    @Override
    public float thunderLevel() {
        float rain = this.world.rainLevel();
        return MixinHelpers.skyThunderLevel(this.world.thunderLevel(), rain, MixinHelpers.fallingRainLevel(rain));
    }
}
