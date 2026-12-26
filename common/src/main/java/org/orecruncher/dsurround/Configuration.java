// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround;

import org.orecruncher.dsurround.config.AuroraQuality;
import org.orecruncher.dsurround.config.AuroraStyle;
import org.orecruncher.dsurround.config.ClockStyle;
import org.orecruncher.dsurround.config.CompassStyle;
import org.orecruncher.dsurround.config.DustStyle;
import org.orecruncher.dsurround.config.FootprintStyle;
import org.orecruncher.dsurround.config.GroundFogQuality;
import org.orecruncher.dsurround.config.LightLevelColors;
import org.orecruncher.dsurround.config.LightLevelMode;
import org.orecruncher.dsurround.config.MarginPosition;
import org.orecruncher.dsurround.config.PocketWatchStyle;
import org.orecruncher.dsurround.config.SkyStyle;
import org.orecruncher.dsurround.config.PuffStyle;
import org.orecruncher.dsurround.config.WaterRippleStyle;
import org.orecruncher.dsurround.config.WindowFrostStyle;
import org.orecruncher.dsurround.lib.config.Comment;
import org.orecruncher.dsurround.lib.config.ConfigPlacement;
import org.orecruncher.dsurround.lib.config.ConfigurationData;
import org.orecruncher.dsurround.lib.config.DoubleSlider;
import org.orecruncher.dsurround.lib.config.Experimental;
import org.orecruncher.dsurround.lib.config.IntegerRange;
import org.orecruncher.dsurround.lib.config.MovedFrom;
import org.orecruncher.dsurround.lib.config.NotAllZero;
import org.orecruncher.dsurround.lib.config.Property;
import org.orecruncher.dsurround.lib.config.RestartRequired;
import org.orecruncher.dsurround.lib.config.Slider;
import org.orecruncher.dsurround.lib.config.TextStyle;
import org.orecruncher.dsurround.lib.config.ToggleList;
import org.orecruncher.dsurround.lib.config.TranslationRoot;
import org.orecruncher.dsurround.lib.platform.ConflictOverrideChoices;

import java.util.List;

@ConfigPlacement(folderName = Constants.MOD_ID, fileName = Constants.MOD_ID)
@TranslationRoot(Constants.MOD_ID + ".config")
@SuppressWarnings("unused")
public class Configuration extends ConfigurationData {

    @Property
    @Comment("General configuration options for the mod")
    public final GeneralOptions generalOptions = new GeneralOptions();

    @Property
    @Comment("Features of the mod's that stand aside while another mod doing the same is installed")
    public final CompatibilityOptions compatibilityOptions = new CompatibilityOptions();

    @Property
    @Comment("Configuration options for modifying Minecraft's Sound System behavior")
    public final SoundSystem soundSystem = new SoundSystem();

    @Property
    @Comment("Configuration options for enhanced sound processing")
    public final EnhancedSounds enhancedSounds = new EnhancedSounds();

    @Property
    @Comment("Configuration options for sounds in general")
    public final SoundOptions soundOptions = new SoundOptions();

    @Property
    @Comment("Configuration options for content some players find frightening")
    public final ScaryContent scaryContent = new ScaryContent();

    @Property
    @Comment("Configuration options for block effects")
    public final BlockEffects blockEffects = new BlockEffects();

    @Property
    @Comment("Configuration options for waterfalls")
    public final WaterfallOptions waterfallOptions = new WaterfallOptions();

    @Property
    @Comment("Configuration options for flame jets")
    public final FlameJetOptions flameJetOptions = new FlameJetOptions();

    @Property
    @Comment("Configuration options for fireflies")
    public final FireflyOptions fireflyOptions = new FireflyOptions();

    @Property
    @Comment("Configuration options for entity effects")
    public final EntityEffects entityEffects = new EntityEffects();

    @Property
    @Comment("Configuration options for footstep accent effects")
    public final FootstepAccents footstepAccents = new FootstepAccents();

    @Property
    @Comment("Configuration options for tweaking particle behavior")
    public final ParticleTweaks particleTweaks = new ParticleTweaks();

    @Property
    @Comment("Configuration options for the target portrait")
    public final TargetPortraitOptions targetPortraitOptions = new TargetPortraitOptions();

    @Property
    @Comment("Configuration options for the compass and clock overlay")
    public final CompassAndClockOptions compassAndClockOptions = new CompassAndClockOptions();

    @Property
    @Comment("Configuration options for the light level overlay")
    public final LightLevelOptions lightLevelOptions = new LightLevelOptions();

    @Property
    @Comment("Configuration options for weather")
    public final WeatherOptions weatherOptions = new WeatherOptions();

    @Property
    @Comment("Configuration options for seasons: what follows the season with any seasons mod, and the mod's own simulated seasons")
    public final SeasonOptions seasonOptions = new SeasonOptions();

    @Property
    @Comment("Configuration options for fog effects")
    public final FogOptions fogOptions = new FogOptions();

    @Property
    @Comment("Configuration options for auroras")
    public final AuroraOptions auroraOptions = new AuroraOptions();

    @Property
    @Comment("Configuration options for world actors: dust devils and the like")
    public final WorldActorOptions worldActorOptions = new WorldActorOptions();

    @Property
    @Comment("Configuration options for modded Music Manager")
    public final MusicManagerOptions musicManagerOptions = new MusicManagerOptions();

    @Property
    @Comment("Configuration options for modifying diagnostic behavior")
    @TextStyle(color = "#0078D4", italic = true)
    @MovedFrom("logging")
    public final Diagnostics diagnostics = new Diagnostics();

    public static class Flags {
        public static final int AUDIO_PLAYER = 0x1;
        public static final int BASIC_SOUND_PLAY = 0x2;
        public static final int RESOURCE_LOADING = 0x4;
    }

    public static class GeneralOptions {

        @Property
        @MovedFrom("logging.enableModUpdateChatMessage")
        @Comment("Enable/disable chat window notification of newer updates available")
        public boolean enableModUpdateChatMessage = true;

        @Property
        @RestartRequired
        @MovedFrom("logging.registerCommands")
        @Comment("Enable/disable registration of client side commands")
        public boolean registerCommands = true;

        @Property
        @Comment("A chat hint when one of the mod's effects takes a large share of each frame while the game runs slowly, at most once for each effect each time the game starts. /dsperf shows the advice at any time")
        public boolean performanceHints = true;
    }

    public static class CompatibilityOptions {

        @Property
        @ToggleList(ConflictOverrideChoices.class)
        @Comment("""
                Features that don't stand aside for a mod doing the same, by the names /dsconflicts gives:
                beach_waves, rain_ripples, waterfall_mist and so on; their own settings decide whether they are on.
                Use when the other mod's own is turned off.
                footstep_effects and off_thread_sound_discard follow a change after a restart; enhanced_sounds,
                client_commands, soft_particles and simulated_seasons always stand aside.""")
        public List<String> useOursAnyway = List.of();
    }

    public static class Diagnostics {

        @Property
        @Comment("Enables/disables debug logging of the mod")
        public boolean enableDebugLogging = false;

        @Property
        @Comment("Bitmask for toggling various debug traces")
        public int traceMask = 0;

        @Property
        @Comment("Enable/disable filtering display of tags in the diagnostics overlay")
        public boolean filteredTagView = true;

        @Property
        @Comment("Play your own Simple Voice Chat or Plasmo Voice voice back to you, with enhanced sound processing, for testing")
        @Experimental
        public boolean voiceChatHearSelf = false;
    }


    public static class SoundSystem {
        @Property
        @Slider(min = 8, max = 16)
        @RestartRequired
        @Comment("The number of sound channels to reserve for streaming sounds (music, biome sounds, records, etc.)")
        public int streamingChannels = 12;

        @Property
        @Slider(min = 0, max = 20 * 10)
        @Comment("Ticks between culled sound events (0 to disable culling)")
        public int cullInterval = 20;

        @Property
        @Comment("Enables/disables cancellation of sound that a player will not hear")
        public boolean enableSoundPruning = true;

        @Property
        @Comment("When the audio device is lost and can't be opened again, try again every few seconds and log the failure once, rather than every tick")
        public boolean throttleDeviceRetries = true;
    }

    public static class EnhancedSounds {
        @Property
        @RestartRequired
        @Comment("Enable/disable enhanced sound processing (reverb, occlusion, etc)")
        public boolean enableEnhancedSounds = true;

        @Property
        @Slider(min = 0, max = 8)
        @RestartRequired
        @Comment("Number of background threads to use for enhanced sound processing (0 means use internal default, 1)")
        public int backgroundThreadWorkers = 0;

        @Property
        @Comment("Enable/disable sound occlusion processing (sound muffling behind blocks)")
        public boolean enableOcclusionProcessing = false;

        @Property
        @Comment("Apply enhanced sound processing to players' voices from Simple Voice Chat or Plasmo Voice")
        @Experimental
        public boolean enableVoiceChatProcessing = true;

        @Property
        @Comment("Check whether reflections reach the player only from each reverb ray's last reflection, instead of from every reflection. Cheaper; may sound different")
        public boolean simplifiedSharedAirspace = false;

        @Property
        @Slider(min = 50, max = 400)
        @Comment("How long reverb rings on after a sound, in percent: 100 is the mod's own, higher gives longer echoes in caves and large rooms")
        // Scales every reverb's decay time (Efx), taken up as it changes
        public int reverbTailLength = 100;

        @Property
        @Slider(min = 50, max = 400)
        @Comment("How loud reverb is against the sound itself, in percent: 100 is the mod's own")
        public int reverbLevel = 100;

        @Property
        @IntegerRange(min = 16, max = 64)
        @RestartRequired
        @Comment("The number of rays to project around a sound location to calculate reverb effect")
        public int reverbRays = 32;

        @Property
        @IntegerRange(min = 2, max = 8)
        @RestartRequired
        @Comment("The number of reflections the ray calculation will perform before ending a ray calculation")
        public int reverbBounces = 4;

        @Property
        @IntegerRange(min = 64, max = 256)
        @RestartRequired
        @Comment("Total distance a reverb ray will traverse before ending calculation")
        // Beyond about 70-100 blocks a longer ray no longer changes which reverb a reflection feeds, only whether a
        // distant surface is found to bounce off; an open-air ray costs in proportion to its length
        public int reverbRayTraceDistance = 128;
    }

    public static class SoundOptions {

        @Property
        @Comment("Discard sounds that are played from a non-client thread")
        public boolean discardNonClientSoundPlays = true;

        @Property
        @Comment("Emit stack trace when discarding sounds")
        public boolean logStacktraceWhenDiscarding = false;

        @Property
        @Comment("Enables replacement of thunder sounds with Dynamic Surroundings' version")
        public boolean replaceThunderSounds = true;

        @Property
        @Comment("Enables sound remapping when sounds are played")
        public boolean remapSounds = true;

        @Property
        @Comment("Play the biomes' background loops (forests, plains, oceans, rivers, wind, caves, underwater); the calls of birds and other animals play either way. Off by itself where AmbientSounds plays its own")
        public boolean enableBiomeTracks = true;

        @Property
        @Slider(min = 0, max = 100)
        @Comment("While a jukebox plays a record nearby, the mod's biome ambience, animal calls and weather sounds play at this volume, in percent, and music lower still (its square: 30 leaves music at 9). Whole within 8 blocks of the record, easing to none at 64, and less as the game's Jukebox/Note Blocks slider turns records down. 100 turns it off")
        public int recordDucking = 30;

        @Property
        @Comment("Volumes for groups of sounds the game's own sliders don't set apart, each multiplying the sliders a sound already has")
        public final CategoryVolumes categoryVolumes = new CategoryVolumes();
    }

    public static class CategoryVolumes {

        @Property
        @Slider(min = 0, max = 400)
        @Comment("Volume of footsteps, in percent: every step sound, the game's, the mod's and other mods', and the mod's footstep accents. 100 plays them as they are; it multiplies the Players, Hostile and Friendly sliders. At 0 the footstep accents aren't worked out. Also on the game's Music & Sounds screen")
        public int footsteps = 100;

        @Property
        @Slider(min = 0, max = 400)
        @MovedFrom("soundOptions.ambientVolumeScaling")
        @Comment("Volume of the mod's biome ambience, in percent: forests, oceans, rivers, wind, caves, crickets, villages. 100 plays it as it is; it multiplies the Ambient slider. At 0 they aren't played at all. Also on the game's Music & Sounds screen")
        public int biomes = 100;

        @Property
        @Slider(min = 0, max = 400)
        @MovedFrom("soundOptions.ambientVolumeScaling")
        @Comment("Volume of the animal calls the mod plays: birds, owls, wolves, coyotes, seagulls, whales, frogs, bees. 100 plays them as they are; it multiplies the Ambient slider. At 0 they aren't played at all. Also on the game's Music & Sounds screen")
        public int animals = 100;

        @Property
        @Slider(min = 0, max = 400)
        @MovedFrom("soundOptions.ambientVolumeScaling")
        @Comment("Volume of the sounds blocks around the player make: waterfalls, dripping water, electric arcs, cracking ice, nether brick and soul sand. 100 plays them as they are; it multiplies the Ambient slider. At 0 they aren't played at all. Also on the game's Music & Sounds screen")
        public int blockAmbience = 100;
    }

    public static class ScaryContent {

        @Property
        @MovedFrom("soundOptions.allowScarySounds")
        @Comment("Enables content that is considered scary: sounds marked as scary, and lightning")
        public boolean allowScaryContent = true;

        @Property
        @Comment("Enable/disable lightning: branching bolts in place of vanilla's, flashes in the sky during thunderstorms, and their thunder. Off while scary content is off")
        public boolean enableLightning = true;

        /**
         * Whether the mod's lightning is shown: allowed as scary content, and turned on
         */
        public boolean lightningAllowed() {
            return this.allowScaryContent && this.enableLightning;
        }
    }

    public static class BlockEffects {

        @Property
        @Slider(min = 16, max = 64)
        @Comment("Radius around the player, in blocks, where block effects (waterfalls, steam, random block effects) are found and shown. Past 32, effects show farther than vanilla particles, at more cost.")
        public int blockEffectRange = 40;

        @Property
        @Comment("Enable/disable steam column effect when liquids are adjacent to hot sources, like lava and magma")
        public boolean steamColumnEnabled = true;

        @Property
        @Comment("How steam looks: MIST, soft puffs that fade into the blocks they meet, or VANILLA, the game's own geyser puffs, which stop at blocks")
        public PuffStyle steamStyle = PuffStyle.MIST;

        @Property
        @Comment("Enable/disable little flames burning in the eyes of skeleton skulls placed in the world (blue soul fire for wither skeleton skulls)")
        public boolean skullFlamesEnabled = true;

        @Property
        @Comment("Enable/disable bubble columns generated underwater")
        public boolean bubbleColumnEnabled = true;

        @Property
        @Comment("The style of water ripple to render when a drop hits a fluid")
        public WaterRippleStyle waterRippleStyle = WaterRippleStyle.PIXELATED_CIRCLE;

        @Property
        @Comment("Enable/disable waves lapping on the shores of oceans and large lakes, bigger in a storm")
        public boolean enableBeachWaves = true;
    }

    public static class FlameJetOptions {
        @Property
        @MovedFrom("blockEffects.flameJetEnabled")
        @Comment("Enable/disable flame jets over lava and nether wart")
        public boolean enableFlameJets = true;

        @Property
        @MovedFrom("blockEffects.flameJetLight")
        @Comment("Enable/disable the flicker of flame jets' and burning mobs' light on their surroundings")
        public boolean enableLight = true;
    }

    public static class WaterfallOptions {
        @Property
        @MovedFrom("blockEffects.waterfallsEnabled")
        @Comment("Enable/disable waterfall effects where flowing water lands; off, it also turns off water froth")
        public boolean enableWaterfalls = true;

        @Property
        @MovedFrom("blockEffects.enableWaterfallSounds")
        @Comment("Enable/disable sounds from waterfalls, and from water stepping down a block")
        public boolean enableSounds = true;

        @Property
        @MovedFrom("blockEffects.enableWaterfallParticles")
        @Comment("Enable/disable particles from waterfalls: their splashes, and the mist and foam where they land")
        public boolean enableParticles = true;

        @Property
        @MovedFrom({"particleEffects.enableWaterfallMist", "worksInProgressOptions.enableWaterfallMist"})
        @Comment("Enable/disable waterfall mist: many small puffs of mist thrown up where a waterfall lands")
        public boolean enableMist = true;

        @Property
        @Comment("How waterfall mist looks: MIST, soft puffs that fade into the water and rock, or VANILLA, the game's own geyser puffs, tinted by the water")
        public PuffStyle mistStyle = PuffStyle.MIST;

        @Property
        @MovedFrom({"particleEffects.enableWaterStepFroth", "worksInProgressOptions.enableWaterStepFroth"})
        @Comment("Enable/disable water froth: foam where flowing water drops one block (with a gentle sound) and around where waterfalls land")
        public boolean enableFroth = true;

        @Property
        @Comment("Enable/disable rings spreading on the water where a waterfall lands; follows the Water Ripple Style")
        public boolean enableRings = true;
    }

    public static class FireflyOptions {
        @Property
        @MovedFrom("blockEffects.firefliesEnabled")
        @Comment("Enable/disable fireflies")
        public boolean enableFireflies = true;

        @Property
        @MovedFrom({"particleEffects.enableFireflyGlow", "worksInProgressOptions.enableFireflyGlow"})
        @Comment("Enable/disable a soft glow around fireflies")
        public boolean enableGlow = true;

        @Property
        @MovedFrom({"particleEffects.enableFireflyLight", "worksInProgressOptions.enableFireflyLight"})
        @Comment("Enable/disable fireflies lighting the grass, leaves and ground close to them. Not shown while a shader pack is in use")
        public boolean enableLight = true;
    }

    public static class EntityEffects {

        @Property
        @Slider(min = 16, max = 64)
        @Comment("The maximum range at which entity special effects are applied")
        public int entityEffectRange = 32;

        @Property
        @Comment("Enable/disable bow pull sound effect")
        public boolean enableBowPull = true;

        @Property
        @Comment("Enable/disable breath effect in cold biomes and underwater")
        public boolean enableBreathEffect = true;

        @Property
        @Comment("Enable/disable breath from animals (cows, sheep, horses, wolves...) near you, along with the breath effect")
        public boolean enableAnimalBreath = true;

        @Property
        @Comment("Enable/disable player toolbar sound effects")
        public boolean enablePlayerToolbarEffect = true;

        @Property
        @Comment("Enable/disable item swing sound effects from players and mobs")
        public boolean enableSwingEffect = true;

        @Property
        @Comment("Enable/disable a breath when you jump, heard by you only")
        public boolean enableJumpSound = false;

        @Property
        @Comment("Enable/disable sound effect when walking through dense brush")
        public boolean enableBrushStepEffect = true;

        @Property
        @Comment("Enable/disable flames like a flame jet's on burning mobs, in place of vanilla's flat fire. Vanilla's fire stays past the entity effect range, with Particles on Minimal and while a shader pack is in use")
        public boolean enableBurningEffect = true;

        @Property
        @Comment("Enable/disable dark mist where a mob's body vanishes when it dies, in place of vanilla's white puffs")
        public boolean enableDeathPuffs = true;

        @Property
        @Comment("Enable/disable numbers popping off mobs and players when their health changes: red for damage, green for healing")
        public boolean enableDamagePopoffs = true;

        @Property
        @Comment("Enable/disable a comic book word over a heavy blow's number")
        public boolean showCritWords = true;

        @Property
        @Comment("Enable/disable footprints left by players and mobs walking on soft ground: dirt, sand, gravel, snow, mud")
        public boolean enableFootprints = true;

        @Property
        @Comment("Enable/disable feet tracking snow, mud, sand and water onto hard ground; needs footprints on")
        public boolean enableTrackedFootprints = true;

        @Property
        @Comment("Enable/disable rings spreading on the water where players and mobs fall in; follows the Water Ripple Style")
        public boolean enableSplashRings = true;

        @Property
        @Comment("Enable/disable rings spreading on the water from players and mobs bobbing, and from boats, with a boat's wake foam; follows the Water Ripple Style")
        public boolean enableBobbingRings = true;

        @Property
        @Comment("The look of players' footprints")
        public FootprintStyle footprintStyle = FootprintStyle.SQUARE;
    }

    public static class FootstepAccents {
        @Property
        @Comment("Enable/disable foot step accents globally")
        public boolean enableAccents = true;

        @Property
        @Comment("Enable/disable accents for armor that is worn")
        public boolean enableArmorAccents = true;

        @Property
        @Comment("Enable/disable accents when it is raining or blocks are waterlogged")
        public boolean enableWetSurfaceAccents = true;

        @Property
        @Comment("Enable/disable accents when the player is walking on squeaky blocks")
        public boolean enableFloorSqueaks = true;
    }

    public static class ParticleTweaks {
        @Property
        @Comment("Enable/disable showing of projectile particle trails")
        public boolean suppressProjectileParticleTrails = false;

        @Property
        @Comment("Smoke, ash, leaves and spores, from the game and other mods, drift with the wind out in the open")
        public boolean windBlowsParticles = true;

        @Property
        @Comment("Falling leaves (cherry, pale oak, poplar and tinted leaves) settle where they land and fade, rather than vanishing, float on water, and are picked up again by a strong wind")
        public boolean leavesSettle = true;
    }

    public static class TargetPortraitOptions {
        @Property
        @Experimental
        @Comment("Shows a portrait of the mob you are looking at in the top left of the screen, with its name and health")
        public boolean enableTargetPortrait = false;

        @Property
        @Experimental
        @Comment("Shows a row of badges under the portrait for the effects showing on the mob")
        public boolean showEffects = true;

        @Property
        @Experimental
        @Comment("Scales the portrait by the specified amount")
        @DoubleSlider(min = 0.5D, max = 3D, step = 0.1D)
        public double scale = 1D;
    }

    public static class CompassAndClockOptions {
        // Each was a switch and a style; the switch is now the style's NONE. The compass style already existed, so
        // its switch being off has to replace whatever style was there.
        @Property
        @Comment("Style of compass rendering, or NONE for no compass display")
        @MovedFrom(value = "compassAndClockOptions.enableCompass", values = "false=NONE", replaces = true)
        public CompassStyle compassStyle = CompassStyle.TRANSPARENT_WITH_INDICATOR;

        @Property
        @Comment("Style of clock rendering, or NONE for no clock display")
        @MovedFrom(value = "compassAndClockOptions.enableClock", values = "false=NONE")
        public ClockStyle clockStyle = ClockStyle.POCKET_WATCH;

        @Property
        @Comment("Look of the pocket watch: CLASSIC (a worn round watch) or SQUARE (a pixel art square watch)")
        public PocketWatchStyle watchStyle = PocketWatchStyle.CLASSIC;

        @Property
        @Comment("Shows the compass and pocket watch in a side or corner of the screen while one is in the hot bar or off hand, rather than above the crosshair while held")
        public boolean showInMargin = false;

        @Property
        @Comment("The side or corner of the screen for the compass and pocket watch when shown there")
        public MarginPosition marginPosition = MarginPosition.LEFT;

        @Property
        @Comment("Scales the display by the specified amount")
        @DoubleSlider(min = 0.5D, max = 4D, step = 0.1D)
        public double scale = 1D;
    }

    public static class LightLevelOptions {
        @Property
        @Comment("The light shown on each block: BLOCK (torches and other lights), SKY (as it is now), or BLOCK_SKY (the brighter of the two)")
        public LightLevelMode mode = LightLevelMode.BLOCK;

        @Property
        @Comment("The colors for the numbers: BRIGHT or DARK")
        public LightLevelColors colors = LightLevelColors.BRIGHT;

        @Property
        @Slider(min = 8, max = 32)
        @Comment("How many blocks out from the player light levels are shown")
        public int range = 16;

        @Property
        @Comment("Shows numbers only where monsters can spawn")
        public boolean hideSafe = false;

        @Property
        @Comment("Shows what the colors mean in the bottom right corner of the screen while light levels are shown")
        public boolean showLegend = true;
    }

    public static class WeatherOptions {
        @Property
        @Comment("Frost forms on the outside of glass windows when it is cold")
        public boolean enableWindowFrost = true;

        @Property
        @Comment("How frost covers a window: OVERALL, in from the edges until the whole pane is frosted, or FRAME, thick along the window's edges and deepest in its corners, the middle staying clear, with snow banked on the sill")
        public WindowFrostStyle windowFrostStyle = WindowFrostStyle.OVERALL;

        @Property
        @Comment("A strong wind picks up bits of the plants around: petals, leaf litter, blades of grass and twigs of dead bushes, tumbling them along the ground and carrying them through the air. They settle when the wind drops, and float on water")
        public boolean enableWindDebris = true;

        @Property
        @Slider(min = 25, max = 100)
        @Comment("How much debris the wind picks up, and the most about at once, as a percent of the most")
        public int windDebrisDensity = 100;

        @Property
        @Comment("Storms: how strong they get, how they surge, and how they sound")
        public final Storms storms = new Storms();

        @Property
        @Comment("Rain, snow and dust storms drawn as particles, and what they leave behind")
        public final Precipitation precipitation = new Precipitation();

        @Property
        @Comment("Clouds, rainbows and halos")
        public final Sky sky = new Sky();
    }

    public static class Storms {
        @Property
        @MovedFrom("weatherOptions.enableStormSimulation")
        @Comment("Enable/disable simulated storms, each storm has its own strength, from a drizzle to a downpour")
        public boolean enableStormSimulation = true;

        @Property
        @Slider(min = 1, max = 100)
        @MovedFrom("weatherOptions.minStormIntensity")
        @Comment("The weakest a storm can be, as a percent of full strength")
        public int minStormIntensity = 10;

        @Property
        @Slider(min = 1, max = 100)
        @MovedFrom("weatherOptions.maxStormIntensity")
        @Comment("The strongest a storm can be, as a percent of full strength")
        public int maxStormIntensity = 100;

        @Property
        @Slider(min = 0, max = 100)
        @MovedFrom("weatherOptions.stormVariation")
        @Comment("How far a storm eases off between its surges, as a percent of its peak")
        public int stormVariation = 40;

        @Property
        @MovedFrom("weatherOptions.enableStormSounds")
        @Comment("Rain sounds that follow the storm's strength, from a patter to a roar, and the sound of blowing dust")
        public boolean enableStormSounds = true;

        @Property
        @Comment("Rain that sounds like what it falls on: ringing on metal, ticking on glass, pattering on leaves, plinking on water, duller on soft ground, boxy on wood")
        public boolean enableRainSurfaces = true;
    }

    public static class Precipitation {
        @Property
        @MovedFrom("weatherOptions.enableParticlePrecipitation")
        @Comment("Draw rain and snow as individual drops instead of vanilla's sheets")
        public boolean enableParticlePrecipitation = true;

        @Property
        @Slider(min = 25, max = 100)
        @MovedFrom("weatherOptions.precipitationDensity")
        @Comment("How many drops of particle rain and snow there are, as a percent of the most")
        public int precipitationDensity = 100;

        @Property
        @Slider(min = 8, max = 32)
        @MovedFrom("weatherOptions.precipitationRange")
        @Comment("How far from the player, in blocks, particle rain, snow and dust are drawn")
        public int precipitationRange = 14;

        @Property
        @Slider(min = 50, max = 250)
        @MovedFrom("weatherOptions.rainDropScale")
        @Comment("How big particle rain drops are drawn, as a percent of their usual size")
        public int rainDropScale = 100;

        @Property
        @Slider(min = 0, max = 100)
        @MovedFrom("weatherOptions.rainTint")
        @Comment("How blue particle rain is: 0 is a nearly colorless pale gray, 100 a deep blue")
        public int rainTint = 15;

        @Property
        @Slider(min = 50, max = 200)
        @MovedFrom("weatherOptions.snowflakeScale")
        @Comment("How big particle snowflakes are drawn, as a percent of their usual size")
        public int snowflakeScale = 100;

        @Property
        @MovedFrom("weatherOptions.enableDustStorms")
        @Comment("With particle rain and snow on, storms in deserts and badlands blow dust and thicken the fog")
        public boolean enableDustStorms = true;

        @Property
        @Comment("How dust storms look: PUFFS, large faint puffs, or MOTES, fine grains in shades of the dust's color filling the air and blowing with the wind, more of them as the storm grows")
        public DustStyle dustStyle = DustStyle.MOTES;

        @Property
        @MovedFrom("weatherOptions.enableAfterRainDrips")
        @Comment("Water drips from leaves and overhanging edges for a while after the rain stops")
        public boolean enableAfterRainDrips = true;

        @Property
        @MovedFrom("weatherOptions.enableSnowOnSides")
        @Comment("With particle snow on, snowflakes blown by the wind against a wall or tree trunk stick to it for a moment")
        public boolean enableSnowOnSides = true;

        @Property
        @MovedFrom("weatherOptions.enableWindowStreaks")
        @Comment("With particle rain on, rain drops run down the outside of windows in stick-and-slide streaks")
        public boolean enableWindowStreaks = true;

        @Property
        @Comment("Shape particle rain, snow and dust, and what they leave behind, on the graphics card each frame rather than on the CPU; turn off if they look wrong")
        public boolean gpuDrops = true;
    }

    public static class Sky {
        @Property
        @MovedFrom("weatherOptions.enableDynamicClouds")
        @Comment("Clouds that change with the weather: scattered puffs that build up through fair afternoons, a low dark deck in a storm, towering in a thunderstorm. Drawn in place of vanilla's clouds")
        public boolean enableDynamicClouds = true;

        @Property
        @Comment("How rainbows, moonbows and halos look: BLOCKY, flat stripes stepping in blocks to suit the game, or REALISTIC, their colors worked out from how light passes through raindrops and ice")
        public SkyStyle skyStyle = SkyStyle.BLOCKY;

        @Property
        @Experimental
        @Comment("As rain eases off with the sun low, a rainbow can show in the sky opposite the sun; after a strong storm, a fainter second bow outside it. By a full moon, a pale moonbow")
        public boolean enableRainbows = true;

        @Property
        @Slider(min = 0, max = 100)
        @Comment("How likely rain clearing with the sun low is to leave a rainbow, as a percent")
        public int rainbowChance = 50;

        @Property
        @Experimental
        @Comment("In cold biomes, under a clear sky, ice in the air can ring the sun with a halo, with a bright sun dog either side of it")
        public boolean enableHalos = true;

        @Property
        @Slider(min = 0, max = 100)
        @Comment("How likely a quarter of a day of cold fair weather is to have a halo, as a percent")
        public int haloChance = 25;
    }

    public static class SeasonOptions {
        @Property
        @Comment("Trees thin out as their leaves fall in late autumn, bare through winter and in leaf again by spring, with simulated seasons, Serene Seasons or Ecliptic Seasons. With Fancy leaves only")
        public boolean seasonalLeafThinning = true;

        @Property
        @Comment("More leaves fall from the trees as they thin in autumn, and few from bare ones in winter, with simulated seasons, Serene Seasons or Ecliptic Seasons")
        public boolean seasonalFallingLeaves = true;

        @Property
        @Comment("Dry windstorms blow through on some autumn and early spring days, as strong as a storm's wind with no rain; with no seasons, on a few days of any time of year")
        public boolean enableWindstorms = true;

        @Property
        @Comment("The mod's own seasons, for when no seasons mod is installed: the year, how long each season lasts, and what changes with it only there")
        public final SimulatedSeasonOptions simulated = new SimulatedSeasonOptions();
    }

    public static class SimulatedSeasonOptions {
        @Property
        @Comment("Enable/disable simulated seasons: a year of four seasons, three parts each, that looks different as it goes. Purely visual, and off while a seasons mod is installed")
        public boolean enableSimulatedSeasons = false;

        @Property
        @IntegerRange(min = 0, max = 30)
        @NotAllZero(value = "seasonDays", message = "dsurround.config.seasonOptions.error.allSeasonsZero")
        @Comment("How many days each part of spring lasts (early, mid and late spring): 0 skips spring")
        public int springDays = 8;

        @Property
        @IntegerRange(min = 0, max = 30)
        @NotAllZero(value = "seasonDays", message = "dsurround.config.seasonOptions.error.allSeasonsZero")
        @Comment("How many days each part of summer lasts: 0 skips summer")
        public int summerDays = 8;

        @Property
        @IntegerRange(min = 0, max = 30)
        @NotAllZero(value = "seasonDays", message = "dsurround.config.seasonOptions.error.allSeasonsZero")
        @Comment("How many days each part of autumn lasts: 0 skips autumn")
        public int autumnDays = 8;

        @Property
        @IntegerRange(min = 0, max = 30)
        @NotAllZero(value = "seasonDays", message = "dsurround.config.seasonOptions.error.allSeasonsZero")
        @Comment("How many days each part of winter lasts: 0 skips winter. With every season at 0, the year stands still in mid spring")
        public int winterDays = 8;

        /**
         * Each season's days a sub-season, spring to winter, each 0 to 30
         */
        public int[] seasonDays() {
            return new int[]{Math.clamp(this.springDays, 0, 30), Math.clamp(this.summerDays, 0, 30),
                    Math.clamp(this.autumnDays, 0, 30), Math.clamp(this.winterDays, 0, 30)};
        }

        /**
         * Whether {@code days} are {@link #seasonDays()}, without making them: asked with every temperature question
         */
        public boolean hasSeasonDays(int[] days) {
            return days[0] == Math.clamp(this.springDays, 0, 30) && days[1] == Math.clamp(this.summerDays, 0, 30)
                    && days[2] == Math.clamp(this.autumnDays, 0, 30) && days[3] == Math.clamp(this.winterDays, 0, 30);
        }

        @Property
        @Comment("The season warms and cools the world: snow instead of rain in winter where it is cool enough, frost and breath when it is cold")
        public boolean seasonalTemperature = true;

        @Property
        @Comment("Leaves turn yellow, orange and red in autumn, tree by tree, brown in winter and fresh green in spring")
        public boolean seasonalLeafColors = true;

        @Property
        @Comment("Grass yellows and browns through autumn, dulls to straw in winter and greens again in spring; leaf litter takes on the trees' autumn colors")
        public boolean seasonalGrassColors = true;
    }

    public static class FogOptions {
        @Property
        @Comment("Enable/disable fog effects")
        public boolean enableFogEffects = true;

        @Property
        @Comment("Enable/disable morning fog effect")
        public boolean enableMorningFog = true;

        @Property
        @Comment("Enable/disable biome fog effect")
        public boolean enableBiomeFog = true;

        @Property
        @Comment("Enable/disable weather fog effect")
        public boolean enableWeatherFog = true;

        // Moved from the weather options, where 0.4.8 kept the switch as the quality's NONE: the pairs carry the
        // switch over as it is, and that NONE as off (the quality's other values leave it on). Declared before the
        // quality, whose NONE (no longer one of its values) is put back to the default on load
        @Property
        @MovedFrom(value = {"weatherOptions.enableGroundFog", "weatherOptions.groundFogQuality"},
                values = {"true=true", "false=false", "NONE=false"})
        @Comment("Mist lying low over the ground in swamps and eerie biomes, drifting with the wind")
        public boolean enableGroundFog = true;

        @Property
        @MovedFrom("weatherOptions.groundFogQuality")
        @Comment("How finely the ground fog is drawn. Fast costs least; Fabulous costs several times Fancy")
        public GroundFogQuality groundFogQuality = GroundFogQuality.FAST;

        @Property
        @Comment("The air wavering with heat over lava and magma, and where it is hot: the Nether, deserts in the sun")
        public boolean enableHeatHaze = true;

        @Property
        @Slider(min = 10, max = 200)
        @Comment("How strongly the heat haze bends what is seen through it, in percent")
        public int heatHazeStrength = 40;
    }

    public static class AuroraOptions {
        @Property
        @Comment("Enable/disable auroras: curtains of light in the night sky, on some nights, over cold biomes")
        public boolean enableAuroras = true;

        @Property
        @Slider(min = 0, max = 100)
        @Comment("Percent of nights with an aurora")
        public int chance = 33;

        @Property
        @Comment("How auroras look: REALISTIC, modeled on real auroras; CINEMATIC, stylized ribbons as in photographs and games; or CLASSIC, the original Dynamic Surroundings curtains")
        public AuroraStyle style = AuroraStyle.REALISTIC;

        @Property
        @Comment("Settings for the classic aurora")
        public final ClassicAurora classic = new ClassicAurora();

        @Property
        @Comment("Settings for the realistic aurora")
        public final RealisticAurora realistic = new RealisticAurora();

        @Property
        @Comment("Settings for the cinematic aurora")
        public final CinematicAurora cinematic = new CinematicAurora();
    }

    public static class ClassicAurora {
        @Property
        @Slider(min = 1, max = 3)
        @MovedFrom("auroraOptions.maxBands")
        @Comment("The most curtains of light an aurora can have")
        public int maxBands = 3;
    }

    public static class RealisticAurora {
        @Property
        @Slider(min = 0, max = 100)
        @Comment("Percent of aurora nights that build into a storm: brighter, redder, and able to reach overhead")
        public int stormChance = 10;

        @Property
        @Comment("How finely the realistic aurora is drawn: FANCY at the screen's size, FAST at half (a quarter of the cost, its finest rays a little softer)")
        public AuroraQuality quality = AuroraQuality.FANCY;

        @Property
        @Comment("A bright moon washes out faint auroras, as it does the real ones")
        public boolean moonWashout = true;
    }

    public static class CinematicAurora {
        @Property
        @Comment("How finely the cinematic aurora is drawn: FAST at half the screen's size (the default: a quarter of the cost, its rays a little softer), FANCY at the screen's size")
        public AuroraQuality quality = AuroraQuality.FAST;
    }

    public static class WorldActorOptions {
        @Property
        @Comment("Enable/disable world actors: things that move through the world on their own, such as dust devils, seen alike by everyone nearby")
        public boolean enableWorldActors = true;

        @Property
        @Comment("Enable/disable dust devils: whirls of dust crossing deserts, badlands and savannas on clear days")
        public boolean enableDustDevils = true;

        @Property
        @Comment("Enable/disable waterspouts: funnels of cloud over open sea, rare in fair weather and more often in storms")
        public boolean enableWaterspouts = true;

        @Property
        @Comment("Enable/disable snowspouts: whirls of powder snow crossing snowy plains and frozen lakes on clear days")
        public boolean enableSnowspouts = true;

        @Property
        @Comment("Enable/disable firespouts: whirls of fire over the Nether's lava lakes, lighting what is around them")
        public boolean enableFirespouts = true;

        @Property
        @Comment("Enable/disable wisps: pale lights over marshes at night, and soul-fire lights over soul sand valleys, that go out as you come near")
        public boolean enableWisps = true;

        @Property
        @Comment("Enable/disable apparitions: a pale, translucent figure that wanders dark forests and swamps at night, turning to watch you, and fades away as you come near. Off while scary content is off")
        public boolean enableApparitions = true;
    }

    public static class MusicManagerOptions {
        @Property
        @RestartRequired
        @Comment("Replace Minecraft's music manager with modded version")
        public boolean replaceMusicManager = true;

        @Property
        @Slider(min = 0, max = 100)
        @Comment("Reduce the wait time between music plays by a percentage")
        public int reduceWaitTime = 0;

        @Property
        @MovedFrom("soundOptions.playBiomeMusicWhileCreative")
        @Comment("Enables playing biome background music while in creative")
        public boolean playBiomeMusicWhileCreative = false;

        @Property
        @Comment("Adds the creative music to the songs that can play while not in creative")
        public boolean playCreativeMusicWhileSurvival = false;

        @Property
        @MovedFrom("soundOptions.displayToastMessagesForMusic")
        @Comment("Enables display of toast messages for credited music")
        public boolean displayToastMessagesForMusic = true;
    }
}
