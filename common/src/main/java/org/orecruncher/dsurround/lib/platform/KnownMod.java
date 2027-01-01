// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import dev.architectury.platform.Platform;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Other mods Dynamic Surroundings changes what it does for: turning a feature off that they provide (see
 * {@link FeatureConflict}), or working with them. A mod known by more than one id (a fork, or a different id on each loader) is one constant, installed if any of
 * its ids is.
 * <p>
 * Whether each is installed is asked of the loader the first time it is wanted, then kept: the loader knows its mods
 * from the start, so this can be asked at any time, even from a mixin's static field. Ids only known at run time (a
 * resource folder's namespace, a script's argument) are asked of the loader directly instead.
 */
public enum KnownMod {

    /**
     * Its own footstep sounds take the place of the mod's step accents and brush step effect
     */
    PRESENCE_FOOTSTEPS(true, "presencefootsteps"),
    /**
     * Does its own sound processing, so the mod's enhanced sound processing is turned off
     */
    SOUND_PHYSICS_REMASTERED(true, "sound_physics_remastered"),
    /**
     * Ray traces sound and does its own reverb, so the mod's enhanced sound processing is turned off
     */
    SOUND_PHYSICS_PERFECTED(true, "sound_physics_perfected"),
    /**
     * Draws rain and snow as particles, so the mod's particle rain, snow, dust storms and rain ripples stand aside
     */
    PARTICLE_RAIN(true, "particlerain"),
    /**
     * Draws rain and snow as particles (NeoForge only), so the mod's particle rain, snow and dust storms stand aside.
     * Its drops splash as vanilla's do, so the mod's water ripples still take their place on water.
     */
    SIMPLE_WEATHER(true, "simple_weather"),
    /**
     * Raises the sound limit; the mod doesn't discard sounds played off the client thread while it is installed
     */
    RAISE_SOUND_LIMIT_SIMPLIFIED(true, "rsls"),
    /**
     * The config screen library; its id differs between Fabric and NeoForge
     */
    CLOTH_CONFIG(true, "cloth-config", "cloth_config"),
    YACL(true, "yet_another_config_lib_v3"),
    /**
     * Runs Fabric mods on NeoForge
     */
    SINYTRA_CONNECTOR(true, "connectormod"),
    /**
     * Seasons, which change temperatures and so whether it rains or snows
     */
    SERENE_SEASONS(true, "sereneseasons"),
    /**
     * Seasons by solar term, which change temperatures and decide by themselves where it snows; used when Serene
     * Seasons isn't installed
     */
    ECLIPTIC_SEASONS(true, "eclipticseasons"),
    /**
     * Quilt runs Fabric mods, but not the client commands the mod registers
     */
    QUILTED_LOADER(true, "quilt_loader"),
    /**
     * Opens the config screen itself, so the mod's own key for it is left unbound
     */
    MODMENU(false, "modmenu"),
    /**
     * Shader packs, which replace the drawing that the mod's own shaders fit into. Oculus is its NeoForge fork.
     */
    IRIS(true, "iris", "oculus"),
    /**
     * Lights the world around burning entities (and held torches), so burning mobs' flames cast no light of the
     * mod's. RyoamicLights is its fork.
     */
    LAMB_DYNAMIC_LIGHTS(true, "lambdynlights", "ryoamiclights"),
    /**
     * Turns vanilla's clouds off (they draw over its distant terrain) and draws clouds of its own, so the mod's dynamic
     * clouds, which follow vanilla's cloud option, would stand aside unexplained
     */
    DISTANT_HORIZONS(true, "distanthorizons"),
    /**
     * Draws particle layers itself on the GPU, with copies of their pipelines and without what a soft pipeline needs
     * bound, so the mod's soft particles stand aside
     */
    ASYNC_PARTICLES(true, "asyncparticles"),
    /**
     * Proximity voice chat; its voices get the mod's enhanced sound processing through
     * {@code runtime.audio.voicechat.PlasmoVoiceAddon}, loaded only when it is installed
     */
    PLASMO_VOICE(true, "plasmovoice"),
    /**
     * Draws rain, frost, snow and dust on windows itself, so the mod's window frost and rain streaks stand aside
     */
    WEATHER_GLASS(true, "weatherglass"),
    /**
     * Realistic Waves (Whitecap in game): a moving sea surface with surf of its own, where the mod's beach waves would
     * lie on the flat water under it
     */
    REALISTIC_WAVES(true, "whitecap"),
    /**
     * Draws its own sky: layered clouds, branching lightning and northern lights
     */
    CIRRUS(true, "cirrus"),
    /**
     * Draws clouds of its own
     */
    BETTER_CLOUDS(true, "betterclouds"),
    /**
     * Wakes and Wakes Reforged (the same id): wakes behind boats and swimmers
     */
    WAKES(true, "wakes"),
    /**
     * Its own falling leaves, piling up on the ground
     */
    RUSTLING_LEAVES(true, "rustling_leaves"),
    /**
     * Light, air and small moving details: among them auroras, foam rolling in on the shores, mist where waterfalls land, and ripples from raindrops, players, mobs and boats
     */
    LIVING_HORIZONS(true, "livinghorizons"),
    /**
     * Visual effects of its own: among them foam along the shores, weather, fog and auroras
     */
    IMMERSIVE_VFX(true, "immersivevfx"),
    /**
     * Its own falling leaves, in place of vanilla's (3.x through the seasons and the wind)
     */
    FALLING_LEAVES(true, "fallingleaves"),
    /**
     * Falling Leaves Plus: leaves of its own falling from each kind of tree, with twigs, acorns and cones
     */
    FALLING_LEAVES_PLUS(true, "fallingleavesplus"),
    /**
     * SuperFancyClouds: clouds of its own in place of vanilla's, changing with the weather
     */
    SUPER_FANCY_CLOUDS(true, "sfcr"),
    /**
     * Fog: reworks the fog itself (rain, underground, biome colors)
     */
    FOG(true, "fog"),
    /**
     * Waves on beaches and rivers, and among its effects boat wakes, ripples from mobs and rain, and waterfall mist
     */
    WAVIFY(true, "wavify"),
    /**
     * Subtle Effects: small details of its own, among them falling leaves that land on the ground and on water
     */
    SUBTLE_EFFECTS(true, "subtle_effects"),
    /**
     * Wilder Wild: among much else, tumbleweeds of its own rolling through deserts and badlands
     */
    WILDER_WILD(true, "wilderwild"),
    /**
     * Particular Reforged: small effects of its own, among them bushes tumbling across dry sandy biomes
     */
    PARTICULAR(true, "particular"),
    /**
     * Living Wind (both its editions): a wind of its own, pushing every particle with it, ours among them (it has our
     * {@code SceneWind.x} and {@code z} answer 0 for that), and petals, grass and specks of its own blown off plants
     */
    LIVING_WIND(true, "livingwind", "livingwind_client"),
    /**
     * AmbientSounds (CreativeMD's): biome loops of its own, so the mod's biome tracks stand aside where it plays
     */
    AMBIENT_SOUNDS(true, "ambientsounds"),
    /**
     * Vampirism (NeoForge): its vampires, players among them, don't breathe, so they show no breath
     */
    VAMPIRISM(true, "vampirism");

    private final boolean showInDiagnostics;
    private final List<String> ids;
    // Asked once, when first wanted; null until then
    private Optional<String> installedId;

    KnownMod(boolean showInDiagnostics, String... ids) {
        this.showInDiagnostics = showInDiagnostics;
        this.ids = List.of(ids);
    }

    /**
     * The mod's ids, the first being its usual one
     */
    public List<String> ids() {
        return this.ids;
    }

    /**
     * Whether it is listed among the mods of interest in the diagnostics overlay
     */
    public boolean showInDiagnostics() {
        return this.showInDiagnostics;
    }

    /**
     * Whether the mod is installed, under any of its ids
     */
    public boolean isInstalled() {
        return this.installedId().isPresent();
    }

    /**
     * The id it is installed under, if it is
     */
    public Optional<String> installedId() {
        var id = this.installedId;
        if (id == null)
            this.installedId = id = this.installedId(Platform::isModLoaded);
        return id;
    }

    /**
     * The id it is installed under, as {@code isModLoaded} says: the first of its ids that is
     */
    Optional<String> installedId(Predicate<String> isModLoaded) {
        return this.ids.stream().filter(isModLoaded).findFirst();
    }
}
