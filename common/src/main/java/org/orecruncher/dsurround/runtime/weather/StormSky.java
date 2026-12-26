// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

/**
 * How dark the storm makes the sky, the fog, the clouds and the light. The game darkens them by the world's rain and
 * thunder levels; on the client they follow the storm's strength instead, so a light storm leaves the sky brighter than
 * a downpour (see {@code mixinutils/StormWeatherAccess}). The sky light level the server works out spawning from is
 * left as the world's.
 */
public final class StormSky {

    private StormSky() {
    }

    /**
     * The thunder level for a storm's darkening. The game's thunder level is its thunder's share times the rain level,
     * so the share is kept and laid over the storm's strength in place of the rain level: a thunderstorm at half
     * strength darkens as half a thunderstorm.
     *
     * @param vanillaThunder the world's thunder level, 0 to 1
     * @param vanillaRain    the world's rain level, 0 to 1
     * @param stormRain      the storm's strength in place of it, 0 to 1, no more than the world's
     */
    public static float thunderLevel(float vanillaThunder, float vanillaRain, float stormRain) {
        if (!(vanillaRain > 0F) || !(vanillaThunder > 0F))
            return 0F;
        float share = Math.min(1F, vanillaThunder / vanillaRain);
        return share * Math.clamp(stormRain, 0F, vanillaRain);
    }
}
