// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.orecruncher.dsurround.lib.Library;

/**
 * Lowering the mod's sounds while a jukebox plays a record nearby (1.12.2's issue #230). The record's own sound fades
 * evenly to nothing 64 blocks out, so the ducking follows it: whole within {@link #NEAR} blocks, easing to none at
 * {@link #FAR}, and as far as the game's Records slider lets the record be heard. It eases in over a second and back out over three once the record ends or the player walks away.
 * <p>
 * What ducks: Biomes and Animals (see {@link VolumeCategory}) and the mod's weather sounds (its rain, the game's heavier
 * rain its storm sounds blend in, its thunder), down to the configured volume; and music, which clashes most with a
 * record, further, to the square of it (30% leaves music at 9%). Footsteps, block sounds and other mods' sounds don't.
 * The state is read wherever the game works out a sound's volume, so it is kept in volatile fields.
 */
public final class RecordDucking {

    /**
     * Within this many blocks of a record, the ducking is whole
     */
    public static final double NEAR = 8D;
    /**
     * A record isn't heard past this many blocks (its sound's range: volume 4, fading evenly)
     */
    public static final double FAR = 64D;
    // How far the ducking moves a tick: in over a second, out over three
    static final float IN_STEP = 1F / 20F;
    static final float OUT_STEP = 1F / 60F;

    private static final Identifier VANILLA_RAIN = SoundEvents.WEATHER_RAIN.location();
    private static final Identifier VANILLA_RAIN_ABOVE = SoundEvents.WEATHER_RAIN_ABOVE.location();

    // How ducked the sounds are now, 0 to 1
    private static volatile float amount;
    // The nearest record's distance, for diagnostics; negative for none
    private static volatile double recordDistance = -1D;

    private RecordDucking() {
    }

    /**
     * How ducked the sounds should be, 0 to 1, for a record this far away
     */
    public static float target(double distance) {
        if (distance <= NEAR)
            return 1F;
        return (float) Mth.clamp((FAR - distance) / (FAR - NEAR), 0D, 1D);
    }

    /**
     * Moves the ducking a tick toward where it should be, quicker in than out
     *
     * @return the ducking now
     */
    static float step(float current, float target) {
        return target > current ? Math.min(target, current + IN_STEP) : Math.max(target, current - OUT_STEP);
    }

    /**
     * How ducked the sounds should be, 0 to 1, for a record this far away played at this loudness
     *
     * @param recordsVolume the game's Records slider, 0 to 1: a record turned down ducks less, one turned off not at all
     */
    public static float target(double distance, float recordsVolume) {
        return target(distance) * Mth.clamp(recordsVolume, 0F, 1F);
    }

    /**
     * Ticks the ducking toward a record this far away, or none (a negative distance)
     *
     * @param recordsVolume the game's Records slider, 0 to 1 (not Master: it turns the record and the ducked
     *                      sounds down alike)
     * @return whether the ducking changed
     */
    public static boolean tick(double nearestRecord, float recordsVolume) {
        recordDistance = nearestRecord;
        var current = amount;
        var next = step(current, nearestRecord < 0D ? 0F : target(nearestRecord, recordsVolume));
        amount = next;
        return next != current;
    }

    public static void reset() {
        amount = 0F;
        recordDistance = -1D;
    }

    /**
     * Sets the ducking, for tests
     */
    static void setAmount(float value) {
        amount = value;
    }

    public static float amount() {
        return amount;
    }

    public static double recordDistance() {
        return recordDistance;
    }

    /**
     * The gain a ducked sound gets, with the ducking at {@code amount} and the configured volume under a record
     *
     * @param volume the configured volume under a record, 0 (silent) to 1 (no ducking)
     */
    static float gain(float amount, float volume) {
        return 1F - amount * (1F - volume);
    }

    /**
     * The scale the ducking gives a sound: 1 for one that doesn't duck or while no record plays
     *
     * @param stormSounds whether the mod plays the rain (its storm sounds), so the game's rain sound is its
     * @param volumePercent the configured volume under a record, 0 to 100
     */
    public static float scale(SoundInstance sound, SoundSource source, boolean stormSounds, int volumePercent) {
        var now = amount;
        if (now <= 0F)
            return 1F;
        var volume = volumePercent / 100F;
        return switch (source) {
            case MUSIC -> gain(now, volume * volume);
            case WEATHER -> isModWeather(sound.getIdentifier(), stormSounds) ? gain(now, volume) : 1F;
            case RECORDS -> 1F;
            default -> {
                var category = VolumeCategories.of(sound);
                yield category == VolumeCategory.BIOMES || category == VolumeCategory.ANIMALS ? gain(now, volume) : 1F;
            }
        };
    }

    /**
     * Whether a weather sound is the mod's: its own, or the game's rain sound while its storm sounds play it
     */
    static boolean isModWeather(Identifier id, boolean stormSounds) {
        if (id.getNamespace().equals(Library.MOD_ID))
            return true;
        return stormSounds && (id.equals(VANILLA_RAIN) || id.equals(VANILLA_RAIN_ABOVE));
    }
}
