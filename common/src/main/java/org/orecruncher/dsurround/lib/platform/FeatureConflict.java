// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import org.orecruncher.dsurround.lib.logging.IModLog;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

import static org.orecruncher.dsurround.lib.platform.KnownMod.*;

/**
 * The mod's features that stand aside for other mods: each is off while any of its mods is installed. Kept in one
 * place so the log and the diagnostics overlay can say what is off and why.
 * <p>
 * These are decided in code rather than by skipping mixins in {@code DSurroundMixinPlugin}: a feature rarely maps to
 * a whole mixin, and code can say why it is off. The plugin is for when another mod's mixin conflicts with ours.
 */
public enum FeatureConflict {

    /**
     * Sound Physics Remastered and Sound Physics Perfected do their own sound processing
     */
    ENHANCED_SOUNDS("Enhanced sound processing", SOUND_PHYSICS_REMASTERED, SOUND_PHYSICS_PERFECTED),
    /**
     * Mods that draw rain and snow as particles of their own
     */
    PARTICLE_WEATHER("Particle rain, snow and dust storms", PARTICLE_RAIN, SIMPLE_WEATHER),
    /**
     * Particle Rain and Living Horizons make their own ripples. Simple Weather's drops splash as vanilla's do, so the mod's ripples still
     * take their place on water.
     */
    RAIN_RIPPLES("Rain ripples on water", PARTICLE_RAIN, LIVING_HORIZONS),
    /**
     * The {@code discardNonClientSoundPlays} option is ignored while Raise Sound Limit Simplified is installed
     */
    OFF_THREAD_SOUND_DISCARD("Discarding sounds played off the client thread", RAISE_SOUND_LIMIT_SIMPLIFIED),
    /**
     * Presence Footsteps' own footstep sounds take their place
     */
    FOOTSTEP_EFFECTS("Wet surface accents and brush step effect", PRESENCE_FOOTSTEPS),
    /**
     * Quilt runs Fabric mods, but not the client commands the mod registers
     */
    CLIENT_COMMANDS("Client commands", QUILTED_LOADER),
    /**
     * LambDynamicLights already lights the world around burning entities
     */
    BURNING_MOB_LIGHT("Light from burning mobs' flames", LAMB_DYNAMIC_LIGHTS),
    /**
     * Distant Horizons draws its own clouds, and turns vanilla's off
     */
    DYNAMIC_CLOUDS("Dynamic clouds", DISTANT_HORIZONS, CIRRUS, BETTER_CLOUDS),
    /**
     * Cirrus draws branching lightning of its own
     */
    LIGHTNING("Lightning", CIRRUS),
    /**
     * Cirrus and Living Horizons draw northern lights of their own
     */
    AURORA("Auroras", CIRRUS, LIVING_HORIZONS),
    /**
     * Weather Glass draws frost and snow on windows itself
     */
    WINDOW_FROST("Window frost", WEATHER_GLASS),
    /**
     * Weather Glass draws rain running down windows itself
     */
    WINDOW_STREAKS("Rain streaks on windows", WEATHER_GLASS),
    /**
     * Realistic Waves draws its own surf on a moving sea, Living Horizons its own foam rolling in on the shores
     */
    BEACH_WAVES("Beach waves", REALISTIC_WAVES, LIVING_HORIZONS),
    /**
     * Wakes draws wakes behind boats and swimmers, and their foam; the rings of something bobbing in place stay
     */
    WAKE_RINGS("Wake rings and foam behind boats and swimmers", WAKES),
    /**
     * Living Horizons rings the water around players, mobs, boats and dropped items itself, and boats' wakes
     */
    ENTITY_WATER_RINGS("Rings on the water from players, mobs and boats, and boats' wakes and foam", LIVING_HORIZONS),
    /**
     * Living Horizons throws up its own mist and droplets where a waterfall lands
     */
    WATERFALL_MIST("Waterfall mist", LIVING_HORIZONS),
    /**
     * Rustling Leaves drops leaves of its own
     */
    SEASONAL_FALLING_LEAVES("Falling leaves following the seasons", RUSTLING_LEAVES),
    /**
     * Particle Rain has fog of its own in wet biomes, as a pack with it has chosen
     */
    GROUND_FOG("Ground fog", PARTICLE_RAIN),
    /**
     * Living Horizons reworks the fog itself (biome air, haze, storms), which the dust storms' fog fought with
     */
    WEATHER_FOG("Weather fog", LIVING_HORIZONS),
    /**
     * Async Particles draws particle layers from copies of their pipelines, past the point that binds a soft one's depth
     * copy: the draw crashes on the unbound block. The layers drawn the vanilla way need nothing bound.
     */
    SOFT_PARTICLES("Soft edges of mist and flames", ASYNC_PARTICLES),
    /**
     * A seasons mod provides the seasons
     */
    SIMULATED_SEASONS("Simulated seasons", SERENE_SEASONS, ECLIPTIC_SEASONS);

    private final String feature;
    private final List<KnownMod> mods;
    // Asked once, when first wanted; null until then
    private Optional<KnownMod> blockingMod;

    FeatureConflict(String feature, KnownMod... mods) {
        this.feature = feature;
        this.mods = List.of(mods);
    }

    /**
     * What is turned off, for the log and diagnostics
     */
    public String feature() {
        return this.feature;
    }

    /**
     * The translation key of what is turned off, for chat
     */
    public String translationKey() {
        return "dsurround.conflict." + this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The mods it stands aside for
     */
    public List<KnownMod> mods() {
        return this.mods;
    }

    /**
     * The installed mod it stands aside for, if there is one
     */
    public Optional<KnownMod> blockingMod() {
        var mod = this.blockingMod;
        if (mod == null)
            this.blockingMod = mod = this.blockingMod(KnownMod::isInstalled);
        return mod;
    }

    /**
     * The installed mod it stands aside for, as {@code isInstalled} says: the first of its mods that is
     */
    Optional<KnownMod> blockingMod(Predicate<KnownMod> isInstalled) {
        return this.mods.stream().filter(isInstalled).findFirst();
    }

    /**
     * Whether it is off because one of its mods is installed
     */
    public boolean isBlocked() {
        return this.blockingMod().isPresent();
    }

    /**
     * A line saying it is off and why, if it is
     */
    public Optional<String> describe() {
        return this.blockingMod().map(mod -> "%s: off (%s installed)".formatted(this.feature, mod.installedId().orElseThrow()));
    }

    /**
     * Logs each feature that is off, and why
     */
    public static void logBlocked(IModLog logger) {
        for (var conflict : values())
            conflict.describe().ifPresent(line -> logger.info("%s", line));
    }
}
