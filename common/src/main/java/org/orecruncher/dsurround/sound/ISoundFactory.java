// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.sound;

import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.Music;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.math.MathStuff;
import org.orecruncher.dsurround.runtime.audio.FixedFilter;

@SuppressWarnings("unused")
public interface ISoundFactory {

    /**
     * Gets the resource location of this sound factory instance.
     */
    Identifier getLocation();

    /**
     * The sound event it plays
     */
    SoundEvent soundEvent();

    /**
     * Creates an attenuated sound instance that is attached to the entity and will move as
     * the entity moves.  The sound instance is not repeated.
     */
    default EntityBoundSoundInstance attachToEntity(Entity entity) {
        return this.attachToEntity(entity, 1F);
    }

    /**
     * Creates an attenuated sound instance that is attached to the entity and will move as the entity moves. The
     * provided factor scales the sound volume. The sound instance is not repeated.
     */
    default EntityBoundSoundInstance attachToEntity(Entity entity, float volumeScale) {
        return this.attachToEntity(entity, volumeScale, 1F, null);
    }

    /**
     * As {@link #attachToEntity(Entity, float)}, its pitch scaled as well, and with a fixed filter of its own if given
     * ({@link FilteredEntitySoundInstance})
     */
    EntityBoundSoundInstance attachToEntity(Entity entity, float volumeScale, float pitchScale, @Nullable FixedFilter filter);

    /**
     * Whether, as a biome's ambient loop, it plays as loud as the wind blows: wind sounds
     */
    default boolean followsWind() {
        return false;
    }

    /**
     * Creates a sound instance that has no attenuation and that will repeat without any
     * delays.
     */
    BackgroundSoundLoop createBackgroundSoundLoop();

    /**
     * Creates a sound instance that has attenuation at the specified location.  The sound will
     * repeat without any delays.
     */
    BackgroundSoundLoop createBackgroundSoundLoopAt(BlockPos pos);

    /**
     * Creates an attenuated sound instance that will play at a location defined by the range
     * parameters around the specified entity player.  This sound instance will be tied to
     * a fixed location.  Mimics a biomes "mood" sound as defined in Minecraft.
     */
    default SimpleSoundInstance createAsMood(Entity entity, int minRange, int maxRange) {
        var offset = MathStuff.randomPoint(minRange, maxRange);
        var position = entity.getEyePosition().add(offset);
        return this.createAtLocation(position, 1F);
    }

    /**
     * Creates a sound instance that plays at the listener (relative, at 0,0,0), so distance never makes it
     * quieter. Repeats only if the factory is repeatable. Mimics the sound profile of a biome "additional" sound as
     * defined in Minecraft.
     */
    SimpleSoundInstance createAsAdditional();

    /**
     * Creates an attenuated sound instance at the center of the specified block location. The
     * sound instance is not repeated.
     */
    default SimpleSoundInstance createAtLocation(BlockPos pos) {
        return this.createAtLocation(Vec3.atCenterOf(pos), 1F);
    }

    /**
     * Creates an attenuated sound instance at the center of the specified block location. The provided factor
     * scales the volume of the sound. The sound instance is not repeated.
     */
    default SimpleSoundInstance createAtLocation(BlockPos pos, float volumeScale) {
        return this.createAtLocation(Vec3.atCenterOf(pos), volumeScale);
    }

    /**
     * Creates a sound instance at the eye location of the specified entity.  This sound instance is not attached
     * to the entity and will be at a fixed location.  The properties of the sound instance are defined by the
     * underlying factory settings.
     */
    default SimpleSoundInstance createAtLocation(Entity entity) {
        return this.createAtLocation(entity.getEyePosition(), 1F);
    }

    /**
     * Creates a sound instance at the specified location. This sound instance is not attached. The properties
     * of the sound instance are defined by the underlying factory settings.
     */
    default SimpleSoundInstance createAtLocation(Vec3 position) {
        return this.createAtLocation(position, 1F);
    }

    /**
     * Creates a sound instance at the specified location. The provided factor scales the sound volume.
     * This sound instance is not attached.  The properties of the sound instance are defined by the underlying
     * factory settings.
     */
    default SimpleSoundInstance createAtLocation(Vec3 position, float volumeScale) {
        return this.createAtLocation(position.x(), position.y(), position.z(), volumeScale);
    }

    /**
     * Creates a sound instance at the specified location. The provided factor scales the sound volume.
     * This sound instance is not attached.  The properties of the sound instance are defined by the underlying
     * factory settings.
     */
    SimpleSoundInstance createAtLocation(double posX, double posY, double posZ, float volumeScale);

    /**
     * As {@link #createAtLocation(double, double, double, float)}, but played in the given category rather than the
     * factory's: a sound standing in for another (a remapped step) keeps the category of the one it replaces
     */
    SimpleSoundInstance createAtLocation(double posX, double posY, double posZ, float volumeScale, SoundSource category);

    /**
     * Creates a Music instance to be used with Minecraft's music manager
     */
    Music createAsMusic();

}
