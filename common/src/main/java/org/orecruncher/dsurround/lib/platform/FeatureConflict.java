// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.logging.IModLog;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.orecruncher.dsurround.lib.platform.KnownMod.*;

/**
 * The mod's features that stand aside for other mods: each is off while any of its mods is installed. Kept in one
 * place so the log and the diagnostics overlay can say what is off and why.
 * <p>
 * These are decided in code rather than by skipping mixins in {@code DSurroundMixinPlugin}: a feature rarely maps to
 * a whole mixin, and code can say why it is off. The plugin is for when another mod's mixin conflicts with ours.
 * <p>
 * A player can have most of them not stand aside, their own settings deciding as without the mod, by its {@link #id()} in the configuration's list of overrides (one
 * of the other mod's features turned off, say): see {@link #setOverrides}. Those only about looks change at once;
 * those the mod reads once at start ({@link Overriding#RESTART}) need a restart; and those where both at once would
 * break something ({@link Overriding#NEVER}) can't be overridden.
 */
public enum FeatureConflict {

    /**
     * Sound Physics Remastered and Sound Physics Perfected do their own sound processing
     */
    ENHANCED_SOUNDS("Enhanced sound processing", Overriding.NEVER, SOUND_PHYSICS_REMASTERED, SOUND_PHYSICS_PERFECTED),
    /**
     * Mods that draw rain and snow as particles of their own, or (ImmersiveVFX) a weather pass of their own
     */
    PARTICLE_WEATHER("Particle rain, snow and dust storms", PARTICLE_RAIN, SIMPLE_WEATHER, IMMERSIVE_VFX),
    /**
     * Particle Rain, Living Horizons, ImmersiveVFX and Wavify make their own ripples. Simple Weather's drops splash as
     * vanilla's do, so the mod's ripples still take their place on water.
     */
    RAIN_RIPPLES("Rain ripples on water", PARTICLE_RAIN, LIVING_HORIZONS, IMMERSIVE_VFX, WAVIFY),
    /**
     * ImmersiveVFX wets the ground in rain itself, so rain soaking into soft ground leaves no damp spot of the mod's
     */
    DAMP_SPOTS("Damp spots where rain soaks into the ground", IMMERSIVE_VFX),
    /**
     * The {@code discardNonClientSoundPlays} option is ignored while Raise Sound Limit Simplified is installed
     */
    OFF_THREAD_SOUND_DISCARD("Discarding sounds played off the client thread", Overriding.RESTART, RAISE_SOUND_LIMIT_SIMPLIFIED),
    /**
     * Presence Footsteps' own footstep sounds take their place
     */
    FOOTSTEP_EFFECTS("Wet surface accents and brush step effect", Overriding.RESTART, PRESENCE_FOOTSTEPS),
    /**
     * Quilt runs Fabric mods, but not the client commands the mod registers
     */
    CLIENT_COMMANDS("Client commands", Overriding.NEVER, QUILTED_LOADER),
    /**
     * LambDynamicLights already lights the world around burning entities
     */
    BURNING_MOB_LIGHT("Light from burning mobs' flames", LAMB_DYNAMIC_LIGHTS),
    /**
     * Distant Horizons draws its own clouds, and turns vanilla's off; Cirrus, Better Clouds, ImmersiveVFX and
     * SuperFancyClouds draw clouds of their own
     */
    DYNAMIC_CLOUDS("Dynamic clouds", DISTANT_HORIZONS, CIRRUS, BETTER_CLOUDS, IMMERSIVE_VFX, SUPER_FANCY_CLOUDS),
    /**
     * Cirrus draws branching lightning of its own
     */
    LIGHTNING("Lightning", CIRRUS),
    /**
     * Cirrus and Living Horizons draw northern lights of their own; ImmersiveVFX draws the sky itself, and ours didn't
     * show under it
     */
    AURORA("Auroras", CIRRUS, LIVING_HORIZONS, IMMERSIVE_VFX),
    /**
     * Weather Glass draws frost and snow on windows itself
     */
    WINDOW_FROST("Window frost", WEATHER_GLASS),
    /**
     * Weather Glass draws rain running down windows itself
     */
    WINDOW_STREAKS("Rain streaks on windows", WEATHER_GLASS),
    /**
     * Realistic Waves draws its own surf on a moving sea, Living Horizons and ImmersiveVFX their own foam on the shores,
     * Wavify its own waves rolling onto beaches
     */
    BEACH_WAVES("Beach waves", REALISTIC_WAVES, LIVING_HORIZONS, IMMERSIVE_VFX, WAVIFY),
    /**
     * Wakes draws wakes behind boats and swimmers, and their foam; the rings of something bobbing in place stay. Wavify
     * draws boats' wakes too.
     */
    WAKE_RINGS("Wake rings and foam behind boats and swimmers", WAKES, WAVIFY),
    /**
     * Living Horizons rings the water around players, mobs, boats and dropped items itself, and boats' wakes; Wavify
     * ripples around mobs and boats' wakes
     */
    ENTITY_WATER_RINGS("Rings on the water from players, mobs and boats, and boats' wakes and foam", LIVING_HORIZONS, WAVIFY),
    /**
     * Living Horizons, ImmersiveVFX and Wavify throw up their own mist where a waterfall lands
     */
    WATERFALL_MIST("Waterfall mist", LIVING_HORIZONS, IMMERSIVE_VFX, WAVIFY),
    /**
     * ImmersiveVFX foams where waterfalls land itself
     */
    WATER_FROTH("Water froth: foam where waterfalls land and where water steps down a block", IMMERSIVE_VFX),
    /**
     * Rustling Leaves, ImmersiveVFX, Falling Leaves and Falling Leaves Plus drop leaves of their own (Falling Leaves
     * from the same chance the mod scales)
     */
    SEASONAL_FALLING_LEAVES("Falling leaves following the seasons", RUSTLING_LEAVES, IMMERSIVE_VFX, FALLING_LEAVES,
            FALLING_LEAVES_PLUS),
    /**
     * Subtle Effects lands the game's falling leaves on the ground and on water itself, and Falling Leaves (3.x) keeps
     * them on the ground: both change the same particle, which would leave a leaf twice
     */
    LEAVES_SETTLE("Falling leaves settling and floating", SUBTLE_EFFECTS, FALLING_LEAVES),
    /**
     * Wilder Wild's tumbleweeds and Particular Reforged's tumbling bushes roll through the same deserts; the rest of
     * the wind debris is kept
     */
    TUMBLEWEEDS("Tumbleweeds", WILDER_WILD, PARTICULAR),
    /**
     * Living Wind blows petals, grass and specks off the same plants, the way its own wind goes; tumbleweeds go too, as
     * its hook leaves them no wind to roll by. Overridden, the debris is carried by the mod's wind
     * ({@link org.orecruncher.dsurround.runtime.weather.SceneWind#carriedX})
     */
    WIND_DEBRIS("Wind blown debris and tumbleweeds", LIVING_WIND),
    /**
     * Particle Rain has fog of its own in wet biomes, as a pack with it has chosen; ImmersiveVFX its own ground mist in
     * most biomes, ours among them; Living Horizons fog on low ground and water, in hollows at night and over swamps
     */
    GROUND_FOG("Ground fog", PARTICLE_RAIN, IMMERSIVE_VFX, LIVING_HORIZONS),
    /**
     * Living Horizons reworks the fog itself (biome air, haze, storms), which the dust storms' fog fought with
     */
    WEATHER_FOG("Weather fog", LIVING_HORIZONS),
    /**
     * ImmersiveVFX sets the fog itself (atmospheric, dynamic, low fog over water), and Living Horizons gives each biome
     * its own colored air and a distance haze, and Fog its own rain, underground and biome fog, so none of the mod's fog
     * effects: morning, biome or weather fog
     */
    FOG_EFFECTS("Fog effects: morning, biome and weather fog", IMMERSIVE_VFX, LIVING_HORIZONS, FOG),
    /**
     * Async Particles draws particle layers from copies of their pipelines, past the point that binds a soft one's depth
     * copy: the draw crashes on the unbound block. The layers drawn the vanilla way need nothing bound.
     */
    SOFT_PARTICLES("Soft edges of mist and flames", Overriding.NEVER, ASYNC_PARTICLES),
    /**
     * A seasons mod provides the seasons
     */
    SIMULATED_SEASONS("Simulated seasons", Overriding.NEVER, SERENE_SEASONS, ECLIPTIC_SEASONS),
    /**
     * AmbientSounds plays biome loops of its own (forests, plains, oceans, wind, caves, underwater), so the mod's
     * background loops stand aside, the calls (birds and other animals) staying: in the dimensions it plays in only,
     * as the handler asks of {@code AmbientSoundsCompat} (where it is silent, ours play). From the 1.12.2 line.
     */
    BIOME_TRACKS("Biome tracks (the biomes' background loops)", AMBIENT_SOUNDS);

    /**
     * Whether a player can have a feature not stand aside with its mod installed
     */
    public enum Overriding {
        /**
         * Yes, and the change is followed at once
         */
        LIVE,
        /**
         * Yes, from the next start: the mod reads it once
         */
        RESTART,
        /**
         * No: both at once would break something (two sound processors on the same sources, a draw that crashes, two
         * calendars, commands the loader can't register)
         */
        NEVER
    }

    // The ids of the conflicts the player has overridden, as the configuration has them now; none until it is set
    private static volatile Supplier<? extends Collection<String>> overrides = List::of;
    // As they were when first set, at start: what a RESTART conflict follows
    @Lifetime(value = Lifetime.Scope.GAME, note = "set once, at start")
    private static volatile Collection<String> startOverrides;

    private final String feature;
    private final Overriding overriding;
    private final List<KnownMod> mods;
    // Asked once, when first wanted; null until then
    private Optional<KnownMod> blockingMod;

    FeatureConflict(String feature, KnownMod... mods) {
        this(feature, Overriding.LIVE, mods);
    }

    FeatureConflict(String feature, Overriding overriding, KnownMod... mods) {
        this.feature = feature;
        this.overriding = overriding;
        this.mods = List.of(mods);
    }

    /**
     * Where the ids of the overridden conflicts come from: the configuration's list, read each time it is wanted, so
     * a change to it is followed. Its ids when first set are those a RESTART conflict follows until the next start.
     */
    public static void setOverrides(Supplier<? extends Collection<String>> source) {
        if (startOverrides == null)
            startOverrides = List.copyOf(source.get());
        overrides = source;
    }

    /**
     * The conflict with this id, if there is one
     */
    public static Optional<FeatureConflict> byId(String id) {
        for (var conflict : values())
            if (conflict.id().equals(id))
                return Optional.of(conflict);
        return Optional.empty();
    }

    /**
     * Its name in the configuration's list of overrides, and the end of its translation key: {@code beach_waves}
     */
    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Overriding overriding() {
        return this.overriding;
    }

    /**
     * The settings it turns off, by their paths in the configuration: the config screen marks them while it does. None
     * for a feature with no switch of its own (rain ripples and wake rings follow the ripple style).
     */
    public List<String> settings() {
        return switch (this) {
            case ENHANCED_SOUNDS -> List.of("enhancedSounds.enableEnhancedSounds");
            case PARTICLE_WEATHER -> List.of("weatherOptions.precipitation.enableParticlePrecipitation",
                    "weatherOptions.precipitation.enableDustStorms");
            case OFF_THREAD_SOUND_DISCARD -> List.of("soundOptions.discardNonClientSoundPlays");
            case FOOTSTEP_EFFECTS -> List.of("footstepAccents.enableWetSurfaceAccents", "entityEffects.enableBrushStepEffect");
            case CLIENT_COMMANDS -> List.of("generalOptions.registerCommands");
            case DYNAMIC_CLOUDS -> List.of("weatherOptions.sky.enableDynamicClouds");
            case LIGHTNING -> List.of("scaryContent.enableLightning");
            case AURORA -> List.of("auroraOptions.enableAuroras");
            case WINDOW_FROST -> List.of("weatherOptions.enableWindowFrost");
            case WINDOW_STREAKS -> List.of("weatherOptions.precipitation.enableWindowStreaks");
            case BEACH_WAVES -> List.of("blockEffects.enableBeachWaves");
            case ENTITY_WATER_RINGS -> List.of("entityEffects.enableSplashRings", "entityEffects.enableBobbingRings");
            case WATERFALL_MIST -> List.of("waterfallOptions.enableMist");
            case WATER_FROTH -> List.of("waterfallOptions.enableFroth");
            case SEASONAL_FALLING_LEAVES -> List.of("seasonOptions.seasonalFallingLeaves");
            case LEAVES_SETTLE -> List.of("particleTweaks.leavesSettle");
            case GROUND_FOG -> List.of("fogOptions.enableGroundFog");
            case WEATHER_FOG -> List.of("fogOptions.enableWeatherFog");
            case FOG_EFFECTS -> List.of("fogOptions.enableFogEffects");
            case SIMULATED_SEASONS -> List.of("seasonOptions.simulated.enableSimulatedSeasons");
            case WIND_DEBRIS -> List.of("weatherOptions.enableWindDebris");
            // Tumbleweeds have no setting of their own: the wind debris one also turns the rest of the debris on. The
            // biome tracks' setting isn't marked off: they still play wherever AmbientSounds is silent
            case RAIN_RIPPLES, DAMP_SPOTS, WAKE_RINGS, BURNING_MOB_LIGHT, SOFT_PARTICLES, TUMBLEWEEDS, BIOME_TRACKS -> List.of();
        };
    }

    /**
     * The conflicts naming a setting (see {@link #settings()}) whose mod is installed: those turning it off, or that
     * the player has had use its own setting
     */
    public static List<FeatureConflict> forSetting(String path) {
        var found = new java.util.ArrayList<FeatureConflict>();
        for (var conflict : values())
            if (conflict.settings().contains(path) && conflict.blockingMod().isPresent())
                found.add(conflict);
        return found;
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
        return "dsurround.conflict." + this.id();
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
     * Whether it is off: one of its mods is installed, and the player hasn't had it not stand aside
     */
    public boolean isBlocked() {
        // The mod first: without it (nearly always) the overrides aren't looked at
        return this.blockingMod().isPresent() && !this.isOverridden();
    }

    /**
     * Whether the player has had it not stand aside with its mod installed, as that takes effect: a RESTART conflict's as it
     * was at start
     */
    public boolean isOverridden() {
        return switch (this.overriding) {
            case LIVE -> this.isListed(overrides.get());
            case RESTART -> {
                var atStart = startOverrides;
                yield atStart != null && this.isListed(atStart);
            }
            case NEVER -> false;
        };
    }

    /**
     * Whether the player's list has it now, whether or not that has taken effect (a RESTART conflict's waits for the
     * next start): what the config screen and {@code /dsconflicts} show as chosen
     */
    public boolean isOverrideListed() {
        return this.isListed(overrides.get());
    }

    /**
     * Whether {@code ids} overrides it: listed, and one that can be overridden
     */
    boolean isListed(Collection<String> ids) {
        return this.overriding != Overriding.NEVER && ids.contains(this.id());
    }

    /**
     * A line saying it is off and why, or that it doesn't stand aside, if one of its mods is installed
     */
    public Optional<String> describe() {
        return this.blockingMod().map(mod -> (this.isOverridden() ? "%s: uses its own setting (%s installed)" : "%s: off (%s installed)")
                .formatted(this.feature, mod.installedId().orElseThrow()));
    }

    /**
     * Logs each feature that is off, and why
     */
    public static void logBlocked(IModLog logger) {
        for (var conflict : values())
            conflict.describe().ifPresent(line -> logger.info("%s", line));
    }
}
