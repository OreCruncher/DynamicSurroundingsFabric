// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.processing;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.orecruncher.dsurround.config.AcousticEntry;
import org.orecruncher.dsurround.config.libraries.IBiomeLibrary;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.config.SyntheticBiome;
import org.orecruncher.dsurround.config.SoundEventType;
import org.orecruncher.dsurround.config.biome.BiomeInfo;
import org.orecruncher.dsurround.eventing.CollectDiagnosticsEvent;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.system.ITickCount;
import org.orecruncher.dsurround.lib.collections.ObjectArray;
import org.orecruncher.dsurround.lib.compat.AmbientSoundsCompat;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.platform.FeatureConflict;
import org.orecruncher.dsurround.runtime.weather.WindService;
import org.orecruncher.dsurround.sound.IAudioPlayer;
import org.orecruncher.dsurround.sound.ISoundFactory;
import org.orecruncher.dsurround.sound.VolumeCategories;

public final class BiomeSoundHandler extends AbstractClientHandler {

    public static final int SCAN_INTERVAL = 4;
    public static final int MOOD_SOUND_MIN_RANGE = 8;
    public static final int MOOD_SOUND_MAX_RANGE = 16;

    private final IBiomeLibrary biomeLibrary;
    private final IAudioPlayer audioPlayer;
    private final ITickCount tickCount;
    private final Scanners scanner;
    private final WindService windService;

    // Scratch map used for calculating what sounds need to be playing. Living Wind shadows it by name and type from a
    // mixin at the head of queueAmbientSounds (dropping our wind loops): renaming or retyping it breaks that mod's launch
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "cleared at each scan, and on connect and disconnect")
    private final Object2FloatOpenHashMap<ISoundFactory> workMap = new Object2FloatOpenHashMap<>(8, Hash.DEFAULT_LOAD_FACTOR);
    // List of emitters that are managing the currently playing biome-related sounds
    @Lifetime(value = Lifetime.Scope.SESSION, note = "stopped and cleared on connect and disconnect; one per sound playing, dropped when done")
    private final ObjectArray<BiomeSoundEmitter> emitters = new ObjectArray<>(8);
    // Scratch list of the sounds from the PLAYER and VILLAGE synthetic biomes
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "cleared at each scan")
    private final ObjectArray<AcousticEntry> playerSounds = new ObjectArray<>(8);

    public BiomeSoundHandler(IBiomeLibrary biomeLibrary, IAudioPlayer audioPlayer, ITickCount tickCount, Scanners scanner, WindService windService, Configuration config, IModLog logger) {
        super("Biome Sounds", config, logger);
        this.windService = windService;
        this.audioPlayer = audioPlayer;
        this.biomeLibrary = biomeLibrary;
        this.tickCount = tickCount;
        this.scanner = scanner;
        this.workMap.defaultReturnValue(0F);
    }

    private void generateBiomeSounds() {
        // Get the biomes that have been scanned in the area along with the amount of area
        // each occupies. For each of these biomes, obtain the sounds for that biome into the
        // work array. The volume of each sound will be scaled by the amount of area being
        // occupied. This will result in the sounds for the most dominant biomes being louder
        // than the others.
        final float area = this.scanner.getBiomeArea();
        for (var kvp : this.scanner.getBiomes().reference2IntEntrySet()) {
            var entries = kvp.getKey().findBiomeSoundMatches();
            final float volume = 0.05F + 0.95F * (kvp.getIntValue() / area);
            for (var entry : entries) {
                var acoustic = entry.getAcoustic();
                // Where the air is still, there is no wind to hear
                if (acoustic.followsWind() && this.windService.isStill())
                    continue;
                // Not played at all while its category volume (Biomes, Animals) is off
                if (VolumeCategories.isSilenced(acoustic, this.config.soundOptions.categoryVolumes))
                    continue;
                // An entry's own volume (a blend by height, say) scales its share; at 0 it isn't playing
                var own = entry.volume();
                if (own > 0F)
                    this.workMap.addTo(acoustic, volume * own);
            }
        }
    }

    /**
     * The biomes' background loops: their own setting, and standing aside where AmbientSounds plays its own (its
     * silent dimensions keep ours). The calls, and the PLAYER and VILLAGE biomes' sounds, don't ask.
     */
    private boolean biomeTracksPlay(Player player) {
        return this.config.soundOptions.enableBiomeTracks
                && !(FeatureConflict.BIOME_TRACKS.isBlocked() && AmbientSoundsCompat.playsIn(player.level()));
    }

    @Override
    public void process(final Player player) {
        // Wind sounds rise and fall with the wind, and swell as gusts pass
        var windScale = this.windService.loopScale();
        this.emitters.forEach(emitter -> {
            if (emitter.followsWind())
                emitter.setWindScale(windScale);
            emitter.tick();
        });
        if ((this.tickCount.getTickCount() % SCAN_INTERVAL) == 0) {
            handleBiomeSounds(player);
        }
    }

    @Override
    public void onConnect() {
        clearSounds();
    }

    @Override
    public void onDisconnect() {
        clearSounds();
    }

    private void handleBiomeSounds(final Player player) {
        this.workMap.clear();

        // Only gather data if the player is alive. If the player is dead, the biome sounds will cease playing.
        if (player.isAlive()) {

            if (biomeTracksPlay(player))
                generateBiomeSounds();

            // The following will look at the PLAYER and VILLAGE biomes, two artificial biomes
            // that are used to configure effects.
            final ObjectArray<AcousticEntry> playerSounds = this.playerSounds;
            playerSounds.clear();

            // Defensive code in case biome information is not obtained for PLAYER or VILLAGE. This is an
            // attempt at compatibility with The Aether mod.
            final BiomeInfo internalPlayerBiomeInfo = this.biomeLibrary.getBiomeInfo(SyntheticBiome.PLAYER);
            if (internalPlayerBiomeInfo != null) {
                playerSounds.addAll(internalPlayerBiomeInfo.findBiomeSoundMatches());
            }

            final BiomeInfo internalVillageBiomeInfo = this.biomeLibrary.getBiomeInfo(SyntheticBiome.VILLAGE);
            if (internalVillageBiomeInfo != null) {
                playerSounds.addAll(internalVillageBiomeInfo.findBiomeSoundMatches());
            }

            var volumes = this.config.soundOptions.categoryVolumes;
            playerSounds.forEach(entry -> {
                var own = entry.volume();
                if (own > 0F && !VolumeCategories.isSilenced(entry.getAcoustic(), volumes))
                    this.workMap.put(entry.getAcoustic(), own);
            });

            // This will cause extra spot sounds to play, like birds chirping, wolves growling, etc.
            handleAddOnSounds(player, this.scanner.playerLogicBiomeInfo());
            handleAddOnSounds(player, internalPlayerBiomeInfo);
            handleAddOnSounds(player, internalVillageBiomeInfo);
        }

        // At this point, we trigger the examination of the existing emitters list, comparing it to the
        // generated work map. Adjustments will be made accordingly.
        queueAmbientSounds();
    }

    private void handleAddOnSounds(Player player, BiomeInfo info) {
        // Defensive code for fake worlds
        if (player == null || info == null)
            return;

        // Calls in a category turned off (Animals, Biomes) aren't played at all
        var volumes = this.config.soundOptions.categoryVolumes;
        info.getExtraSound(SoundEventType.MOOD, RANDOM)
                .filter(s -> !VolumeCategories.isSilenced(s, volumes))
                .ifPresent(s -> {
                    var instance = s.createAsMood(player, MOOD_SOUND_MIN_RANGE, MOOD_SOUND_MAX_RANGE);
                    this.audioPlayer.play(instance);
                });

        info.getExtraSound(SoundEventType.ADDITION, RANDOM)
                .filter(s -> !VolumeCategories.isSilenced(s, volumes))
                .ifPresent(s -> {
                    var instance = s.createAsAdditional();
                    this.audioPlayer.play(instance);
                });
    }

    private void queueAmbientSounds() {
        // Iterate through the existing emitters:
        // * If done, remove
        // * If not in the incoming list, fade out
        // * If it does exist, update volume throttle and fade in if needed
        this.emitters.removeIf(entry -> {
            if (entry.isDone()) {
                return true;
            }
            final float volume = this.workMap.getFloat(entry.getSoundEvent());
            if (volume > 0) {
                entry.setVolumeScale(volume);
                if (entry.isFading())
                    entry.fadeIn();
                this.workMap.removeFloat(entry.getSoundEvent());
            } else if (!entry.isFading()) {
                entry.fadeOut();
            }
            return false;
        });

        // Any sounds left in the list are new and need an emitter created.
        this.workMap.forEach((fx, volume) -> {
            final BiomeSoundEmitter e = new BiomeSoundEmitter(this.logger, this.audioPlayer, fx);
            if (e.followsWind())
                e.setWindScale(this.windService.loopScale());
            e.setVolumeScale(volume);
            this.emitters.add(e);
        });
    }

    public void clearSounds() {
        this.emitters.forEach(BiomeSoundEmitter::stop);
        this.emitters.clear();
        this.workMap.clear();
    }

    @Override
    protected void gatherDiagnostics(CollectDiagnosticsEvent event) {
        var panelText = event.getSectionText(CollectDiagnosticsEvent.Section.Emitters);
        this.emitters.forEach(backgroundAcousticEmitter -> panelText.add(Component.literal(backgroundAcousticEmitter.toString())));
    }
}
