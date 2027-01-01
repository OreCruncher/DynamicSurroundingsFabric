// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixinutils;

import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.biome.BiomeMusicSelector;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.config.libraries.ISoundLibrary;
import org.orecruncher.dsurround.config.libraries.ITagLibrary;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.function.Guard;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.processing.CloudHandler;
import org.orecruncher.dsurround.processing.FogHandler;
import org.orecruncher.dsurround.processing.GroundFogHandler;
import org.orecruncher.dsurround.processing.LightningHandler;
import org.orecruncher.dsurround.processing.PrecipitationHandler;
import org.orecruncher.dsurround.processing.WindowFrostHandler;
import org.orecruncher.dsurround.runtime.weather.IWeatherSimulation;
import org.orecruncher.dsurround.runtime.weather.RainSurfaceTally;
import org.orecruncher.dsurround.runtime.weather.StormSky;

/**
 * Static class definitions with mixins do not work well. Any statics have been placed
 * here for mixin access.
 */
public class MixinHelpers {
    public static final IModLog LOGGER = ContainerManager.memoize(IModLog.class);
    public static final ITagLibrary TAG_LIBRARY = ContainerManager.resolve(ITagLibrary.class);
    public static final ISoundLibrary SOUND_LIBRARY = ContainerManager.resolve(ISoundLibrary.class);
    public static final Configuration.SoundSystem soundSystemConfig = ContainerManager.resolve(Configuration.SoundSystem.class);
    public static final Configuration.FootstepAccents footstepAccentsConfig = ContainerManager.resolve(Configuration.FootstepAccents.class);
    public static final Configuration.ParticleTweaks particleTweaksConfig = ContainerManager.resolve(Configuration.ParticleTweaks.class);
    public static final Configuration.SoundOptions soundOptions = ContainerManager.resolve(Configuration.SoundOptions.class);
    public static final Configuration.FogOptions fogOptions = ContainerManager.resolve(Configuration.FogOptions.class);
    public static final Configuration.WeatherOptions weatherOptions = ContainerManager.resolve(Configuration.WeatherOptions.class);
    public static final Configuration.MusicManagerOptions musicOptions = ContainerManager.resolve(Configuration.MusicManagerOptions.class);
    public static final BiomeMusicSelector BIOME_MUSIC = new BiomeMusicSelector();
    // What the last rain sounds fell on, shown by the precipitation handler's diagnostics
    public static final RainSurfaceTally RAIN_SURFACES = ContainerManager.resolve(RainSurfaceTally.class);

    // Mixin bodies run every frame, tick or particle inside the game's own code: a failure is logged a few times and
    // the game's own behavior used in its place, rather than thrown into the game
    public static final Guard LEAF_FALL_GUARD = Guard.named("Falling leaves");
    public static final Guard FOG_TINT_GUARD = Guard.named("Fog color tint");
    public static final Guard FOG_FINISH_GUARD = Guard.named("Fog past the render distance");
    public static final Guard SKY_TINT_GUARD = Guard.named("Sky color tint");
    public static final Guard SUNSET_TINT_GUARD = Guard.named("Sunrise and sunset color tint");
    public static final Guard STORM_RAIN_LEVEL_GUARD = Guard.named("Storm rain level");
    public static final Guard RAIN_SOUND_GUARD = Guard.named("Storm rain sound");
    /**
     * Whether the level renderer's main pass is running: particle weather is drawn in place of vanilla's only then
     * (see MixinLevelRenderer). Render thread only.
     */
    public static boolean inLevelMainPass;
    /**
     * The thread ticking vanilla's rain (ClientLevel.tickWeatherEffects, wrapped, see MixinClientLevel) while it does,
     * otherwise null. The rain's hooks (its level in MixinLevel, its splashes and sound in MixinClientLevel) act only
     * then, and only on that thread: other threads read the rain level too. It needn't be the client's: Async Particles
     * ticks the rain on a worker. Hooked inside the method itself, they would be lost to a mod that wraps it (Iris on
     * 1.21.11 wraps the method there).
     */
    public static volatile Thread rainTickThread;
    public static final Guard GROUND_FOG_GUARD = Guard.named("Drawing ground fog");
    public static final Guard WINDOW_FROST_GUARD = Guard.named("Drawing window frost");
    public static final Guard PRECIPITATION_GUARD = Guard.named("Drawing particle rain and snow");
    public static final Guard RAIN_SPLASH_GUARD = Guard.named("Vanilla rain splash suppression");
    public static final Guard WIND_BLOWN_GUARD = Guard.named("Marking wind blown particles");
    public static final Guard WIND_DRIFT_GUARD = Guard.named("Wind drift");
    public static final Guard LEAVES_SETTLE_GUARD = Guard.named("Settling leaves");
    public static final Guard FIREFLY_GUARD = Guard.named("Firefly bush fireflies");
    public static final Guard VANILLA_FIRE_GUARD = Guard.named("Vanilla fire suppression on burning mobs");
    public static final Guard DEATH_PUFF_GUARD = Guard.named("Death mist");
    public static final Guard LIGHTNING_GUARD = Guard.named("Lightning");
    public static final Guard CLOUDS_GUARD = Guard.named("Dynamic clouds");
    public static final Guard PRECIPITATION_AHEAD_GUARD = Guard.named("Building rain and snow ahead");
    // The sound engine's hooks: each sound as it plays, and each playing sound on every tick of the sound engine
    public static final Guard SOUND_FILTER_GUARD = Guard.named("Blocking, culling and remapping sounds");
    public static final Guard SOUND_RANGE_GUARD = Guard.named("Pruning sounds out of range");
    public static final Guard SOUND_VOLUME_GUARD = Guard.named("Adjusting sound volume");
    public static final Guard SOUND_START_GUARD = Guard.named("Starting a sound's enhanced processing");
    public static final Guard SOUND_TICK_GUARD = Guard.named("Updating a sound's enhanced processing");
    public static final Guard SOUND_STOP_GUARD = Guard.named("Stopping a sound's enhanced processing");

    // Resolved on first use, not when this class loads. A holder class rather than ContainerManager.memoize():
    // the biome library is used for every biome fog color lookup (hundreds per frame), and a memoized proxy goes
    // through reflection on every call.
    private static final class BiomeLibraryHolder {
        static final IBiomeLibrary INSTANCE = ContainerManager.resolve(IBiomeLibrary.class);
    }

    public static IBiomeLibrary biomeLibrary() {
        return BiomeLibraryHolder.INSTANCE;
    }

    // Read twice a frame and once a tick by the weather renderer
    private static final class WeatherSimulationHolder {
        static final IWeatherSimulation INSTANCE = ContainerManager.resolve(IWeatherSimulation.class);
    }

    public static IWeatherSimulation weatherSimulation() {
        return WeatherSimulationHolder.INSTANCE;
    }

    /**
     * Whether vanilla's rain is being ticked, on this thread (see {@link #rainTickThread})
     */
    public static boolean inRainTick() {
        var thread = rainTickThread;
        return thread != null && thread == Thread.currentThread();
    }

    /**
     * The storm's strength in place of the world's rain level, where vanilla ticks its rain and snow. Not scaled by a
     * season's lighter rain: Ecliptic Seasons scales the tick's level and its rain sound itself. The game's level, if
     * working it out fails. Read a few times a tick: no lambda.
     */
    public static float stormRainLevel(float vanillaLevel) {
        try {
            return weatherSimulation().rainLevel(vanillaLevel);
        } catch (Throwable t) {
            STORM_RAIN_LEVEL_GUARD.failed(t);
            return vanillaLevel;
        }
    }

    /**
     * How much falls, in place of the world's rain level, where vanilla draws its rain and snow and thickens its rain
     * fog: the storm's strength, no heavier than a season's lighter rain (see IWeatherSimulation.precipitationLevel). The
     * game's level, if working it out fails. Read a few times a frame: no lambda.
     */
    public static float fallingRainLevel(float vanillaLevel) {
        try {
            return weatherSimulation().precipitationLevel(vanillaLevel);
        } catch (Throwable t) {
            STORM_RAIN_LEVEL_GUARD.failed(t);
            return vanillaLevel;
        }
    }

    /**
     * The thunder level for the storm's darkening of the sky, the fog, the clouds and the light: the thunder's share
     * of the rain laid over the storm's strength (see StormSky.thunderLevel). The game's level, if working it out fails.
     *
     * @param stormRain the storm's level in place of the rain's, from {@link #fallingRainLevel}
     */
    public static float skyThunderLevel(float vanillaThunder, float vanillaRain, float stormRain) {
        try {
            return StormSky.thunderLevel(vanillaThunder, vanillaRain, stormRain);
        } catch (Throwable t) {
            STORM_RAIN_LEVEL_GUARD.failed(t);
            return vanillaThunder;
        }
    }

    // Asked every frame to tint the fog's color
    private static final class FogHandlerHolder {
        static final FogHandler INSTANCE = ContainerManager.resolve(FogHandler.class);
    }

    public static FogHandler fogHandler() {
        return FogHandlerHolder.INSTANCE;
    }

    // Asked every frame whether it draws the weather
    private static final class PrecipitationHolder {
        static final PrecipitationHandler INSTANCE = ContainerManager.resolve(PrecipitationHandler.class);
    }

    public static PrecipitationHandler precipitation() {
        return PrecipitationHolder.INSTANCE;
    }

    // Asked every frame to draw the mist
    private static final class GroundFogHolder {
        static final GroundFogHandler INSTANCE = ContainerManager.resolve(GroundFogHandler.class);
    }

    public static GroundFogHandler groundFog() {
        return GroundFogHolder.INSTANCE;
    }

    // Asked every frame to draw the frost on windows
    private static final class WindowFrostHolder {
        static final WindowFrostHandler INSTANCE = ContainerManager.resolve(WindowFrostHandler.class);
    }

    public static WindowFrostHandler windowFrost() {
        return WindowFrostHolder.INSTANCE;
    }

    // Asked every frame to draw the lightning, and as each lightning bolt arrives and is drawn
    private static final class LightningHolder {
        static final LightningHandler INSTANCE = ContainerManager.resolve(LightningHandler.class);
    }

    public static LightningHandler lightning() {
        return LightningHolder.INSTANCE;
    }

    // Asked every frame to draw the clouds
    private static final class CloudsHolder {
        static final CloudHandler INSTANCE = ContainerManager.resolve(CloudHandler.class);
    }

    public static CloudHandler clouds() {
        return CloudsHolder.INSTANCE;
    }

}
