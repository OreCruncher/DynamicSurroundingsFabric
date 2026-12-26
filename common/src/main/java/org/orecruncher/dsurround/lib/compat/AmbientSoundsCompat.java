// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.compat;

import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.Library;
import org.orecruncher.dsurround.lib.logging.FailSafes;
import org.orecruncher.dsurround.lib.platform.KnownMod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Whether AmbientSounds (CreativeMD's, 6.x) plays its sounds in a level, so the biome tracks stand aside there only
 * ({@code FeatureConflict.BIOME_TRACKS}; from the 1.12.2 line, for its 3.x). Asked of its engine as its own tick does
 * ({@code AmbientSounds.TICK_HANDLER.engine.getDimension(level)}) by reflection, the same classes on Fabric and
 * NeoForge, so nothing is compiled against it. It is silent in a dimension it has no entry for and in those its config
 * lists as silent (both its fallback dimension, named {@code silent}), in one marked {@code mute}, in one whose volume
 * its config sets to 0, everywhere while its own volume is 0, and while its engine isn't loaded (it failed to read its
 * engine). Asked each time (its config screen changes the volumes, a reload makes another engine), as seldom as the
 * biome sounds scan. Anything amiss there leaves it taken as silent, so ours play, logged once.
 */
public final class AmbientSoundsCompat {

    /**
     * The name of AmbientSounds' fallback dimension, where it plays nothing
     */
    static final String SILENT = "silent";

    private static boolean resolved;
    private static boolean failed;
    private static @Nullable Field tickHandler;
    private static @Nullable Field engineField;
    private static @Nullable Method getDimension;
    private static @Nullable Field nameField;
    private static @Nullable Field muteField;
    private static @Nullable Field dimensionVolumeField;
    private static @Nullable Object config;
    private static @Nullable Field volumeField;

    private AmbientSoundsCompat() {
    }

    /**
     * Whether AmbientSounds plays its sounds in the level: always false without it
     */
    public static boolean playsIn(Level level) {
        if (!KnownMod.AMBIENT_SOUNDS.isInstalled() || failed)
            return false;
        if (!resolved)
            resolve();
        if (failed)
            return false;
        try {
            var handler = tickHandler.get(null);
            var engine = handler == null ? null : engineField.get(handler);
            if (engine == null || volumeField.getDouble(config) <= 0D)
                return false;
            var dimension = getDimension.invoke(engine, level);
            return dimension != null && plays((String) nameField.get(dimension), muteField.getBoolean(dimension),
                    dimensionVolumeField.getDouble(dimension));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            turnOff("Unable to ask AmbientSounds where it plays", e);
            return false;
        }
    }

    /**
     * Whether AmbientSounds plays in a dimension of its: not its silent fallback, not muted, not turned down to nothing
     */
    static boolean plays(@Nullable String name, boolean mute, double volume) {
        return !SILENT.equals(name) && !mute && volume > 0D;
    }

    /**
     * Logs why, once (it stays off), and lists it in {@code /dsconflicts}
     */
    private static void turnOff(String what, Throwable e) {
        var message = "%s; the biome tracks will play: %s".formatted(what, e);
        Library.LOGGER.warn("%s", message);
        FailSafes.turnedOff(AmbientSoundsCompat.class, message);
    }

    private static void resolve() {
        resolved = true;
        try {
            var mod = Class.forName("team.creative.ambientsounds.AmbientSounds");
            tickHandler = mod.getField("TICK_HANDLER");
            config = mod.getField("CONFIG").get(null);
            volumeField = config.getClass().getField("volume");
            engineField = Class.forName("team.creative.ambientsounds.engine.AmbientTickHandler").getField("engine");
            getDimension = Class.forName("team.creative.ambientsounds.engine.AmbientEngine").getMethod("getDimension", Level.class);
            var dimension = Class.forName("team.creative.ambientsounds.dimension.AmbientDimension");
            nameField = dimension.getField("name");
            muteField = dimension.getField("mute");
            dimensionVolumeField = dimension.getField("volumeSetting");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            turnOff("Unable to reach AmbientSounds' engine", e);
        }
    }
}
