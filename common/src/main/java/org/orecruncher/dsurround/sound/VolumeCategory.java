// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.Configuration;

import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * The mod's category volumes ({@link Configuration.CategoryVolumes}): groups of sounds the game's own sliders don't set
 * apart, each with a volume multiplying the sliders a sound already has. A sound joins one with
 * {@code "ds_volume_category"} in a {@code sounds.json}, by the name here; footsteps also gather the game's and other
 * mods' step sounds (see {@link FootstepSounds}).
 */
public enum VolumeCategory {
    FOOTSTEPS("footsteps", volumes -> volumes.footsteps);

    private final String name;
    private final ToIntFunction<Configuration.CategoryVolumes> percent;

    VolumeCategory(String name, ToIntFunction<Configuration.CategoryVolumes> percent) {
        this.name = name;
        this.percent = percent;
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
