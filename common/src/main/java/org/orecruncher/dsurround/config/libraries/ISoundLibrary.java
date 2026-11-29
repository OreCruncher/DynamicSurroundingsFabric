// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config.libraries;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.orecruncher.dsurround.config.IndividualSoundConfigEntry;
import org.orecruncher.dsurround.sound.ISoundFactory;
import org.orecruncher.dsurround.sound.SoundMetadata;

import java.util.Collection;
import java.util.Optional;

/**
 * Sound events, sound factories, sound mappings and per-sound player settings. Client thread only.
 */
public interface ISoundLibrary extends ILibrary {

    SoundEvent getSound(final String sound);
    SoundEvent getSound(final Identifier sound);
    Collection<SoundEvent> getRegisteredSoundEvents();
    SoundMetadata getSoundMetadata(final Identifier sound);

    /**
     * The category a sound is played in, for the sound settings screen: its label and the category its preview plays in
     */
    SoundSource getSoundCategory(final Identifier sound);
    Optional<ISoundFactory> getSoundFactory(Identifier factoryLocation);
    ISoundFactory getSoundFactoryOrDefault(Identifier factoryLocation);
    ISoundFactory getSoundFactoryForMusic(Music music);

    Optional<SoundInstance> mapSound(SoundInstance soundInstance);
    boolean isBlocked(final Identifier id);
    boolean isCulled(final Identifier id);
    float getVolumeScale(SoundSource category, Identifier id);
    Collection<IndividualSoundConfigEntry> getIndividualSoundConfigs();
    void saveIndividualSoundConfigs(Collection<IndividualSoundConfigEntry> configs);
}
