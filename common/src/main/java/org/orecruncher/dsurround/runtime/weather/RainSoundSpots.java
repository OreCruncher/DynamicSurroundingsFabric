// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.runtime.weather;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.lib.random.IRandomizer;

/**
 * Where around the player a rain sound plays (see MixinClientLevel's rain sound). Vanilla plays it on the last of the
 * tick's rain splashes, each anywhere in the square of the Weather Radius option, evenly: as the ground grows with the
 * distance, few sounds come close (at the default radius of 10, 3% within 2 blocks, half past 8). A surface the player stands on,
 * under only part of the rain about, got few of them, and its own rain (see {@link RainSurface}), a clip with each, came
 * and went: in the 1.12.2 line, where the same was measured, a 5x5 patch of glass got 14% of the sounds and its rain
 * swung 17 dB. Here a sound's spot is picked on its own, any way round, out to the radius but mostly near
 * ({@link #distance}), on what the rain lands on there, as vanilla's splash would be: 49% of the sounds and 3 dB there.
 * Vanilla's spot stays when no column nearby will do.
 */
public final class RainSoundSpots {

    /**
     * How many columns are tried for a sound's spot before vanilla's is kept: a column whose rain lands out of vanilla's
     * reach up or down (a cliff, a cave's roof), or doesn't rain, is passed over
     */
    public static final int TRIES = 4;

    /**
     * How far above or below the camera the rain may land, as vanilla's splashes
     */
    public static final int REACH_Y = 10;

    /**
     * Vanilla's volume and pitch for the rain in the open and on a roof above
     */
    public static final float OPEN_VOLUME = 0.2F;
    public static final float OPEN_PITCH = 1F;
    public static final float ABOVE_VOLUME = 0.1F;
    public static final float ABOVE_PITCH = 0.5F;

    private RainSoundSpots() {
    }

    /**
     * What the spot is picked from: the level's columns, as vanilla's rain tick reads them
     */
    public interface Columns {
        /**
         * The y of the column's MOTION_BLOCKING heightmap: the first block above where the rain lands
         */
        int heightmapY(int x, int z);

        /**
         * Whether it rains (not snows, nor nothing) where it lands, given the heightmap's position
         */
        boolean rains(int x, int y, int z);

        int minY();

        static Columns of(ClientLevel level) {
            var pos = new BlockPos.MutableBlockPos();
            return new Columns() {
                @Override
                public int heightmapY(int x, int z) {
                    return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                }

                @Override
                public boolean rains(int x, int y, int z) {
                    return level.getPrecipitationAt(pos.set(x, y, z)) == Biome.Precipitation.RAIN;
                }

                @Override
                public int minY() {
                    return level.getMinY();
                }
            };
        }
    }

    /**
     * Where a rain sound plays
     *
     * @param landing the block the rain lands on, which vanilla plays its sound at the center of
     * @param above   whether it is vanilla's rain on a roof above rather than the rain in the open: the rain lands more
     *                than a block over the camera, and the camera is under cover
     */
    public record Spot(BlockPos landing, boolean above) {
    }

    /**
     * How far from the player a sound plays, horizontally, from a roll of 0 to 1: {@code radius * roll^2}, so with a
     * radius of 10, 45% within 2 blocks, 63% within 4 and 77% within 6, half within 2.5
     */
    public static double distance(double roll, int radius) {
        return radius * roll * roll;
    }

    /**
     * Picks a spot for a rain sound near the camera, or null if no column tried will do
     *
     * @param radius the Weather Radius option, the reach of vanilla's splashes
     */
    public static @Nullable Spot find(Columns columns, BlockPos camera, int radius, IRandomizer random) {
        for (int i = 0; i < TRIES; i++) {
            double distance = distance(random.nextDouble(), radius);
            double angle = random.nextDouble() * Math.PI * 2D;
            int x = (int) Math.floor(camera.getX() + 0.5D + Math.cos(angle) * distance);
            int z = (int) Math.floor(camera.getZ() + 0.5D + Math.sin(angle) * distance);
            int y = columns.heightmapY(x, z);
            // As vanilla's splashes: above the bottom of the world, within reach up and down, and raining
            if (y <= columns.minY() || y > camera.getY() + REACH_Y || y < camera.getY() - REACH_Y || !columns.rains(x, y, z))
                continue;
            var landing = new BlockPos(x, y - 1, z);
            return new Spot(landing, isAbove(columns, camera, landing.getY()));
        }
        return null;
    }

    /**
     * Whether the rain landing at a height is heard as on a roof above, as vanilla decides it
     */
    public static boolean isAbove(Columns columns, BlockPos camera, int landingY) {
        return landingY > camera.getY() + 1 && columns.heightmapY(camera.getX(), camera.getZ()) > camera.getY();
    }

    /**
     * The volume for a spot's sound: vanilla's for the open or above, scaled as the volume handed in was scaled from
     * vanilla's for the sound it came with (a seasons mod's lighter rain turns it down)
     */
    public static float volume(boolean above, boolean cameAbove, float volume) {
        float scale = volume / (cameAbove ? ABOVE_VOLUME : OPEN_VOLUME);
        return scale * (above ? ABOVE_VOLUME : OPEN_VOLUME);
    }

    /**
     * The pitch for a spot's sound, scaled as the volume is (see {@link #volume})
     */
    public static float pitch(boolean above, boolean cameAbove, float pitch) {
        float scale = pitch / (cameAbove ? ABOVE_PITCH : OPEN_PITCH);
        return scale * (above ? ABOVE_PITCH : OPEN_PITCH);
    }
}
