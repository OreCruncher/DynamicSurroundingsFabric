// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.music;

import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.Music;
import org.jetbrains.annotations.NotNull;
import org.orecruncher.dsurround.gui.sound.SoundToast;
import org.orecruncher.dsurround.lib.GameUtils;
import org.orecruncher.dsurround.lib.di.ContainerManager;
import org.orecruncher.dsurround.lib.gui.ColorPalette;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.ModLog;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.sound.IAudioPlayer;

import java.util.Locale;

public final class DSurroundMusicManager extends MusicManager {

    private static final IModLog LOGGER = ModLog.createChild(ContainerManager.resolve(IModLog.class), "MusicManager");
    private static final IAudioPlayer AUDIO_PLAYER = ContainerManager.resolve(IAudioPlayer.class);

    /**
     * Ticks from the sound engine first being ready to the first track. Vanilla waits 100 ticks from the game's
     * start, but nothing ticks here until the engine has loaded at the end of the loading screen, so that wait would
     * be spent in silence on the title screen.
     */
    private static final int FIRST_TRACK_DELAY = 20;

    private boolean pauseTicking;
    private boolean soundSystemReady;

    public DSurroundMusicManager(Minecraft minecraft) {
        super(minecraft);
    }

    @Override
    public void tick() {
        if (!this.pauseTicking && AUDIO_PLAYER.isSoundSystemAvailable()) {
            if (!this.soundSystemReady) {
                this.soundSystemReady = true;
                this.nextSongDelay = Math.min(this.nextSongDelay, FIRST_TRACK_DELAY);
            }
            super.tick();
        }
    }

    /**
     * Credited music gets our toast, unless the game shows its own "now playing" toast (its Music Toast option), which
     * names the track through {@link #getCurrentMusicTranslationKey()}. Only once the song is heard, as the game's own:
     * with the Music or Master slider at 0 the game starts it silently, or not at all, and leaves {@code toastShown}
     * false. Asked before playing, every song never heard got a toast (fixed on 1.12.2 in 0600e250).
     */
    @Override
    public void startPlaying(@NotNull Music music) {
        super.startPlaying(music);
        if (this.toastShown)
            this.showToast();
    }

    /**
     * The game calls this when a sound slider is raised above 0: a song started silently gets its toast then, ours
     * as the game's
     */
    @Override
    public void showNowPlayingToastIfNeeded() {
        boolean waiting = !this.toastShown;
        super.showNowPlayingToastIfNeeded();
        if (waiting && this.toastShown)
            this.showToast();
    }

    private void showToast() {
        var music = this.currentMusic;
        if (music != null && MixinHelpers.musicOptions.displayToastMessagesForMusic
                && !GameUtils.getGameSettings().musicToast().get().renderToast())
            SoundToast.from(music.getIdentifier());
    }

    /**
     * The game names the current track in its toast and on the pause screen by this key. Tracks it has no translation
     * for (ours and resource packs') are named by their title and author instead, when their sound metadata has them.
     * <p>
     * Another mod may give a key with nothing in {@link #currentMusic}: Music and Melody returns its own playlist's
     * track here, which it plays itself (#215). Such a key is passed on as it is.
     */
    @Override
    public String getCurrentMusicTranslationKey() {
        var key = super.getCurrentMusicTranslationKey();
        var music = this.currentMusic;
        if (key == null || music == null)
            return key;

        var metaData = MixinHelpers.SOUND_LIBRARY.getSoundMetadata(music.getIdentifier());
        var title = metaData.hasTitle() ? metaData.getTitle() : null;
        var author = metaData.getCredits().isEmpty() ? null : metaData.getCredits().getFirst().author();
        return NowPlayingName.of(key, Language.getInstance()::has, title, author);
    }

    /**
     * Whether this tick starts a new track: nothing is playing and the wait is over. Situational music asked for at
     * any other time only decides whether the current track is replaced and how long the wait can be. The game counts
     * the wait down before checking it, so the wait is over at 1.
     * <p>
     * Only meaningful during {@link #tick()}, the game's one caller of situational music, which has already checked
     * that the manager is not paused and the sound system is available.
     */
    public boolean isTrackStarting() {
        return this.currentMusic == null && this.nextSongDelay <= 1;
    }

    public void doCommand(Commands command) {
        switch (command) {
            case PAUSE -> this.setPaused(true);
            case RESET -> {
                this.stopPlaying();
                this.nextSongDelay = 100;
                this.pauseTicking = false;
            }
            case UNPAUSE -> this.setPaused(false);
            default -> {
            }
        }
    }

    public void setPaused(boolean paused) {
        if (paused) {
            LOGGER.info("Pausing MusicManager");
            this.pauseTicking = true;
            this.stopPlaying();
        } else {
            LOGGER.info("Unpausing MusicManager");
            this.nextSongDelay = 100;
            this.pauseTicking = false;
        }
    }

    public Component whatsPlaying() {
        if (!AUDIO_PLAYER.isSoundSystemAvailable()) {
            return Component.translatable("dsurround.text.musicmanager.unavailable");
        }

        if (this.currentMusic == null) {
            return Component.translatable("dsurround.text.musicmanager.nothing");
        }

        // Lookup meta information; getSoundMetadata never returns null
        var metaData = MixinHelpers.SOUND_LIBRARY.getSoundMetadata(this.currentMusic.getIdentifier());
        if (metaData.hasTitle() && !metaData.getCredits().isEmpty()) {
            var title = metaData.getTitle().copy().withColor(ColorPalette.PUMPKIN_ORANGE.getValue());
            var author = metaData.getCredits().getFirst().author().copy().withColor(ColorPalette.WHEAT.getValue());
            return Component.translatable("dsurround.text.musicmanager.playing", title, author, Component.translationArg(this.currentMusic.getIdentifier()));
        }

        // The name the game gives its own tracks in its "now playing" toast, translated; else the title, if there is one
        var translated = NowPlayingName.translatedKey(super.getCurrentMusicTranslationKey(), Language.getInstance()::has);
        if (translated != null)
            return Component.translatable(translated).withColor(ColorPalette.PUMPKIN_ORANGE.getValue());
        if (metaData.hasTitle())
            return metaData.getTitle().copy().withColor(ColorPalette.PUMPKIN_ORANGE.getValue());
        return Component.literal(this.currentMusic.getIdentifier().toString());
    }

    public String getDiagnosticText() {
        String result = "Nothing playing";
        if (!AUDIO_PLAYER.isSoundSystemAvailable()) {
            result = "Audio system not available";
        } else {
            if (this.currentMusic != null)
                result = this.currentMusic.getIdentifier().toString();
            result = "%d (%s)".formatted(this.nextSongDelay, result);
            if (this.pauseTicking)
                result += " (PAUSED)";
        }
        return "Music Manager: " + result;
    }

    public enum Commands {
        RESET,
        PAUSE,
        UNPAUSE;

        public String commandName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Commands of(String name) {
            return Commands.valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

}
