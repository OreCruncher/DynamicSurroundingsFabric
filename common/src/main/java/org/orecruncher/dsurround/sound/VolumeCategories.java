// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;
import org.orecruncher.dsurround.lib.Lifetime;

import java.util.Map;

/**
 * Which category volume ({@link VolumeCategory}) a sound belongs to, and the scale that gives it: the category a
 * {@code sounds.json} tags it with ({@code "ds_volume_category"}), or, for the game's and other mods' steps, which
 * carry no tag, footsteps (see {@link FootstepSounds}).
 */
public final class VolumeCategories {

    // The sounds sounds.json files tag, as of the last reload
    @Lifetime(value = Lifetime.Scope.GAME, note = "replaced on each reload")
    private static volatile Map<Identifier, VolumeCategory> tagged = Map.of();

    private VolumeCategories() {
    }

    /**
     * The tagged sounds, at each reload
     */
    public static void rebuild(Map<Identifier, VolumeCategory> sounds) {
        tagged = Map.copyOf(sounds);
    }

    /**
     * The category a sound belongs to, or null for none
     */
    public static @Nullable VolumeCategory of(SoundInstance sound) {
        var category = tagged.get(sound.getIdentifier());
        if (category != null)
            return category;
        return FootstepSounds.isStep(sound) ? VolumeCategory.FOOTSTEPS : null;
    }

    /**
     * The category a sound belongs to by its id, or null for none: for the sound settings screen, which lists sounds
     * by id
     */
    public static @Nullable VolumeCategory of(Identifier id) {
        var category = tagged.get(id);
        if (category != null)
            return category;
        return FootstepSounds.isStep(id) ? VolumeCategory.FOOTSTEPS : null;
    }

    /**
     * The game source a sound plays in and, if it has one, its category, for diagnostics: "ambient/biomes"
     */
    public static String sourceName(SoundInstance sound) {
        var category = of(sound);
        var source = sound.getSource().getName();
        return category == null ? source : source + "/" + category.getName();
    }

    /**
     * Whether a factory's sound is in a category turned off, so it needn't play at all: the biome sounds, which are
     * tagged, are skipped rather than played silent
     */
    public static boolean isSilenced(ISoundFactory factory, Configuration.CategoryVolumes volumes) {
        var category = tagged.get(factory.soundEvent().location());
        return category != null && category.percent(volumes) == 0;
    }

    /**
     * The scale its category volume gives a sound: 1 for a sound in none, or while every volume plays as it is
     */
    public static float scale(SoundInstance sound, Configuration.CategoryVolumes volumes) {
        if (volumes.footsteps == 100 && volumes.biomes == 100 && volumes.animals == 100 && volumes.blockAmbience == 100)
            return 1F;
        var category = of(sound);
        return category == null ? 1F : category.percent(volumes) / 100F;
    }
}
