// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;

import java.util.Locale;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

/**
 * The mod's category volumes ({@link Configuration.CategoryVolumes}): groups of sounds the game's own sliders don't set
 * apart, each with a volume multiplying the sliders a sound already has. A sound joins one with
 * {@code "ds_volume_category"} in a {@code sounds.json}, by the name here; footsteps also gather the game's and other
 * mods' step sounds (see {@link FootstepSounds}). Each has a slider on the game's Music & Sounds page, in this order.
 */
public enum VolumeCategory {
    FOOTSTEPS("footsteps", "footsteps", volumes -> volumes.footsteps, (volumes, value) -> volumes.footsteps = value),
    BIOMES("biomes", "biomes", volumes -> volumes.biomes, (volumes, value) -> volumes.biomes = value),
    ANIMALS("animals", "animals", volumes -> volumes.animals, (volumes, value) -> volumes.animals = value),
    BLOCK_AMBIENCE("block_ambience", "blockAmbience", volumes -> volumes.blockAmbience, (volumes, value) -> volumes.blockAmbience = value);

    private final String name;
    private final String property;
    private final ToIntFunction<Configuration.CategoryVolumes> percent;
    private final ObjIntConsumer<Configuration.CategoryVolumes> setter;

    VolumeCategory(String name, String property, ToIntFunction<Configuration.CategoryVolumes> percent, ObjIntConsumer<Configuration.CategoryVolumes> setter) {
        this.name = name;
        this.property = property;
        this.percent = percent;
        this.setter = setter;
    }

    /**
     * The name a {@code sounds.json} gives it
     */
    public String getName() {
        return this.name;
    }

    /**
     * Its volume, in percent: 100 plays its sounds as they are
     */
    public int percent(Configuration.CategoryVolumes volumes) {
        return this.percent.applyAsInt(volumes);
    }

    public void setPercent(Configuration.CategoryVolumes volumes, int value) {
        this.setter.accept(volumes, value);
    }

    /**
     * The translation key of its name, its configuration property's
     */
    public String translationKey() {
        return "dsurround.config.soundOptions.categoryVolumes." + this.property;
    }

    /**
     * The category by its name, ignoring case, or null for none by that name
     */
    public static @Nullable VolumeCategory byName(String name) {
        var wanted = name.toLowerCase(Locale.ROOT);
        for (var category : values())
            if (category.name.equals(wanted))
                return category;
        return null;
    }
}
